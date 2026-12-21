package com.commafeed.backend.service;

import com.commafeed.CommaFeedConfiguration;
import com.commafeed.backend.model.FeedEntry;
import com.commafeed.backend.model.FeedEntryContent;

import dev.cel.checker.CelStandardDeclarations;
import dev.cel.common.CelAbstractSyntaxTree;
import dev.cel.common.CelOptions;
import dev.cel.common.CelValidationException;
import dev.cel.common.types.SimpleType;
import dev.cel.compiler.CelCompiler;
import dev.cel.compiler.CelCompilerFactory;
import dev.cel.runtime.CelEvaluationException;
import dev.cel.runtime.CelRuntime;
import dev.cel.runtime.CelRuntimeFactory;
import dev.cel.runtime.CelStandardFunctions;

import jakarta.inject.Singleton;

import org.apache.commons.lang3.StringUtils;
import org.jsoup.Jsoup;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Singleton
public class FeedEntryFilteringService {

    static final Set<CelStandardDeclarations.StandardFunction> ALLOWED_DECLARATIONS =
            EnumSet.of(
                    CelStandardDeclarations.StandardFunction.LOGICAL_AND,
                    CelStandardDeclarations.StandardFunction.LOGICAL_OR,
                    CelStandardDeclarations.StandardFunction.LOGICAL_NOT,
                    CelStandardDeclarations.StandardFunction.EQUALS,
                    CelStandardDeclarations.StandardFunction.NOT_EQUALS,
                    CelStandardDeclarations.StandardFunction.CONTAINS,
                    CelStandardDeclarations.StandardFunction.STARTS_WITH,
                    CelStandardDeclarations.StandardFunction.ENDS_WITH,
                    CelStandardDeclarations.StandardFunction.MATCHES);

    // && and || are evaluated natively by the runtime and have no runtime function entry
    static final Set<CelStandardFunctions.StandardFunction> ALLOWED_RUNTIME_FUNCTIONS =
            EnumSet.of(
                    CelStandardFunctions.StandardFunction.LOGICAL_NOT,
                    CelStandardFunctions.StandardFunction.EQUALS,
                    CelStandardFunctions.StandardFunction.NOT_EQUALS,
                    CelStandardFunctions.StandardFunction.CONTAINS,
                    CelStandardFunctions.StandardFunction.STARTS_WITH,
                    CelStandardFunctions.StandardFunction.ENDS_WITH,
                    CelStandardFunctions.StandardFunction.MATCHES);

    private static final FeedEntry TEST_ENTRY = initTestEntry();

    private final ExecutorService executor = Executors.newCachedThreadPool();
    private final CommaFeedConfiguration config;
    private final CelCompiler celCompiler;
    private final CelRuntime celRuntime;

    public FeedEntryFilteringService(CommaFeedConfiguration config) {
        this.config = config;

        CelOptions celOptions =
                CelOptions.current()
                        .enableComprehension(false)
                        .maxRegexProgramSize(config.feedRefresh().filteringExpressions().maxRegexProgramSize())
                        .build();
        this.celCompiler =
                CelCompilerFactory.standardCelCompilerBuilder()
                        .setOptions(celOptions)
                        .setStandardMacros(List.of())
                        .setStandardDeclarations(
                                CelStandardDeclarations.newBuilder().includeFunctions(ALLOWED_DECLARATIONS).build())
                        .addVar("title", SimpleType.STRING)
                        .addVar("titleLower", SimpleType.STRING)
                        .addVar("author", SimpleType.STRING)
                        .addVar("authorLower", SimpleType.STRING)
                        .addVar("content", SimpleType.STRING)
                        .addVar("contentLower", SimpleType.STRING)
                        .addVar("url", SimpleType.STRING)
                        .addVar("urlLower", SimpleType.STRING)
                        .addVar("categories", SimpleType.STRING)
                        .addVar("categoriesLower", SimpleType.STRING)
                        .build();
        this.celRuntime =
                CelRuntimeFactory.plannerRuntimeBuilder()
                        .setOptions(celOptions)
                        .setStandardFunctions(
                                CelStandardFunctions.newBuilder().includeFunctions(ALLOWED_RUNTIME_FUNCTIONS).build())
                        .build();
    }

    private static FeedEntry initTestEntry() {
        FeedEntry entry = new FeedEntry();
        entry.setUrl("https://github.com/Athou/commafeed");

        FeedEntryContent content = new FeedEntryContent();
        content.setAuthor("Athou");
        content.setTitle("Merge pull request #662 from Athou/dw8");
        content.setContent("Merge pull request #662 from Athou/dw8");
        entry.setContent(content);
        return entry;
    }

    /** Throws if the filter is invalid, by evaluating it against a test entry */
    public void validateFilter(String filter) throws FeedEntryFilterException {
        filterMatchesEntry(filter, TEST_ENTRY);
    }

    public boolean filterMatchesEntry(String filter, FeedEntry entry) throws FeedEntryFilterException {
        if (StringUtils.isBlank(filter)) {
            return true;
        }

        String title = entry.getContent().getTitle() == null ? "" : Jsoup.parse(entry.getContent().getTitle()).text();
        String author = entry.getContent().getAuthor() == null ? "" : entry.getContent().getAuthor();
        String content =
                entry.getContent().getContent() == null ? "" : Jsoup.parse(entry.getContent().getContent()).text();
        String url = entry.getUrl() == null ? "" : entry.getUrl();
        String categories = entry.getContent().getCategories() == null ? "" : entry.getContent().getCategories();

        Map<String, Object> data = new HashMap<>();
        data.put("title", title);
        data.put("titleLower", title.toLowerCase());

        data.put("author", author);
        data.put("authorLower", author.toLowerCase());

        data.put("content", content);
        data.put("contentLower", content.toLowerCase());

        data.put("url", url);
        data.put("urlLower", url.toLowerCase());

        data.put("categories", categories);
        data.put("categoriesLower", categories.toLowerCase());

        Future<Object> future = executor.submit(() -> evaluateCelExpression(filter, data));
        Object result;
        try {
            result =
                    future.get(
                            config.feedRefresh().filteringExpressions().evaluationTimeout().toMillis(),
                            TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new FeedEntryFilterException("interrupted while evaluating expression " + filter, e);
        } catch (ExecutionException e) {
            throw new FeedEntryFilterException("Exception while evaluating expression " + filter, e);
        } catch (TimeoutException e) {
            future.cancel(true);
            throw new FeedEntryFilterException("Took too long evaluating expression " + filter, e);
        }

        return Boolean.TRUE.equals(result);
    }

    private Object evaluateCelExpression(String expression, Map<String, Object> data)
            throws CelValidationException, CelEvaluationException {
        CelAbstractSyntaxTree ast = celCompiler.compile(expression).getAst();
        CelRuntime.Program program = celRuntime.createProgram(ast);
        return program.eval(data);
    }

    @SuppressWarnings("serial")
    public static class FeedEntryFilterException extends Exception {
        public FeedEntryFilterException(String message, Throwable t) {
            super(message, t);
        }
    }
}
