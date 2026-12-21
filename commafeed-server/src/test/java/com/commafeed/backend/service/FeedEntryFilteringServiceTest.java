package com.commafeed.backend.service;

import com.commafeed.CommaFeedConfiguration;
import com.commafeed.backend.model.FeedEntry;
import com.commafeed.backend.model.FeedEntryContent;
import com.commafeed.backend.service.FeedEntryFilteringService.FeedEntryFilterException;

import dev.cel.checker.CelStandardDeclarations;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mockito;

import java.time.Duration;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

class FeedEntryFilteringServiceTest {
    private CommaFeedConfiguration config;

    private FeedEntryFilteringService service;

    private FeedEntry entry;

    @BeforeEach
    void init() {
        config = Mockito.mock(CommaFeedConfiguration.class, Mockito.RETURNS_DEEP_STUBS);
        Mockito.when(config.feedRefresh().filteringExpressions().evaluationTimeout())
                .thenReturn(Duration.ofSeconds(30));
        Mockito.when(config.feedRefresh().filteringExpressions().maxRegexProgramSize()).thenReturn(10_000);

        service = new FeedEntryFilteringService(config);

        entry = new FeedEntry();
        entry.setUrl("https://github.com/Athou/commafeed");

        FeedEntryContent content = new FeedEntryContent();
        content.setAuthor("Athou");
        content.setTitle("Merge pull request #662 from Athou/dw8");
        content.setContent("Merge pull request #662 from Athou/dw8");
        entry.setContent(content);
    }

    @Test
    void emptyFilterMatchesFilter() throws FeedEntryFilterException {
        Assertions.assertTrue(service.filterMatchesEntry(null, entry));
    }

    @Test
    void blankFilterMatchesFilter() throws FeedEntryFilterException {
        Assertions.assertTrue(service.filterMatchesEntry("", entry));
    }

    @Test
    void simpleEqualsExpression() throws FeedEntryFilterException {
        Assertions.assertTrue(service.filterMatchesEntry("author == \"Athou\"", entry));
    }

    @Test
    void simpleNotEqualsExpression() throws FeedEntryFilterException {
        Assertions.assertTrue(service.filterMatchesEntry("author != \"other\"", entry));
    }

    @Test
    void containsExpression() throws FeedEntryFilterException {
        Assertions.assertTrue(service.filterMatchesEntry("author.contains(\"Athou\")", entry));
    }

    @Test
    void titleContainsExpression() throws FeedEntryFilterException {
        Assertions.assertTrue(service.filterMatchesEntry("title.contains(\"Merge\")", entry));
    }

    @Test
    void urlContainsExpression() throws FeedEntryFilterException {
        Assertions.assertTrue(service.filterMatchesEntry("url.contains(\"github\")", entry));
    }

    @Test
    void andExpression() throws FeedEntryFilterException {
        Assertions.assertTrue(service.filterMatchesEntry("author == \"Athou\" && url.contains(\"github\")", entry));
    }

    @Test
    void orExpression() throws FeedEntryFilterException {
        Assertions.assertTrue(service.filterMatchesEntry("author == \"other\" || url.contains(\"github\")", entry));
    }

    @Test
    void notExpression() throws FeedEntryFilterException {
        Assertions.assertTrue(service.filterMatchesEntry("!(author == \"other\")", entry));
    }

    @Test
    void incorrectExpressionThrowsException() {
        Assertions.assertThrows(
                FeedEntryFilterException.class, () -> service.filterMatchesEntry("not valid cel", entry));
    }

    @Test
    void falseValueReturnsFalse() throws FeedEntryFilterException {
        Assertions.assertFalse(service.filterMatchesEntry("false", entry));
    }

    @Test
    void trueValueReturnsTrue() throws FeedEntryFilterException {
        Assertions.assertTrue(service.filterMatchesEntry("true", entry));
    }

    @Test
    void startsWithExpression() throws FeedEntryFilterException {
        Assertions.assertTrue(service.filterMatchesEntry("title.startsWith(\"Merge\")", entry));
    }

    @Test
    void endsWithExpression() throws FeedEntryFilterException {
        Assertions.assertTrue(service.filterMatchesEntry("url.endsWith(\"commafeed\")", entry));
    }

    @Test
    void categoriesContainsExpression() throws FeedEntryFilterException {
        FeedEntryContent content = entry.getContent();
        content.setCategories("tech, programming, java");
        entry.setContent(content);
        Assertions.assertTrue(service.filterMatchesEntry("categories.contains(\"programming\")", entry));
    }

    @Test
    void caseInsensitiveAuthorMatchUsingLowerVariable() throws FeedEntryFilterException {
        Assertions.assertTrue(service.filterMatchesEntry("authorLower == \"athou\"", entry));
    }

    @Test
    void caseInsensitiveTitleMatchUsingLowerVariable() throws FeedEntryFilterException {
        Assertions.assertTrue(service.filterMatchesEntry("titleLower.contains(\"merge\")", entry));
    }

    @Test
    void caseInsensitiveUrlMatchUsingLowerVariable() throws FeedEntryFilterException {
        Assertions.assertTrue(service.filterMatchesEntry("urlLower.contains(\"github\")", entry));
    }

    @Test
    void caseInsensitiveContentMatchUsingLowerVariable() throws FeedEntryFilterException {
        Assertions.assertTrue(service.filterMatchesEntry("contentLower.contains(\"merge\")", entry));
    }

    @Test
    void caseInsensitiveCategoriesMatchUsingLowerVariable() throws FeedEntryFilterException {
        FeedEntryContent content = entry.getContent();
        content.setCategories("Tech, Programming, Java");
        entry.setContent(content);
        Assertions.assertTrue(service.filterMatchesEntry("categoriesLower.contains(\"tech\")", entry));
    }

    @Test
    void matchesExpression() throws FeedEntryFilterException {
        Assertions.assertTrue(service.filterMatchesEntry("title.matches(\"^Merge.*#[0-9]+\")", entry));
    }

    /** Expressions as generated by react-querybuilder's CEL export in FilteringExpressionEditor.tsx */
    @Nested
    class UiGeneratedExpressions {

        @ParameterizedTest
        @ValueSource(
                strings = {
                    "author == \"Athou\"",
                    "author != \"other\"",
                    "title.contains(\"pull request\")",
                    "title.startsWith(\"Merge\")",
                    "url.endsWith(\"commafeed\")",
                    "!title.contains(\"other\")",
                    "!title.startsWith(\"other\")",
                    "!url.endsWith(\"other\")",
                    "title.matches(\"#\\\\d+ from\")",
                    "!title.matches(\"\\\"quoted\\\"\")",
                    "title.contains(\"\")",
                    "author == \"Athou\" && url.contains(\"github\")",
                    "author == \"other\" || (titleLower.contains(\"merge\") && !contentLower.contains(\"other\"))",
                    "(author == \"other\" || (url.contains(\"github\") && (title.startsWith(\"Merge\"))))",
                    // empty groups are exported as "1 == 1"
                    "1 == 1",
                    "title.contains(\"Merge\") && 1 == 1",
                })
        void uiGeneratedExpressionMatches(String filter) throws FeedEntryFilterException {
            service.validateFilter(filter);
            Assertions.assertTrue(service.filterMatchesEntry(filter, entry));
        }

        @ParameterizedTest
        @ValueSource(
                strings = {
                    "author == \"other\"",
                    "title.contains(\"other\")",
                    "!title.startsWith(\"Merge\")",
                    "title.matches(\"^other\")",
                    "author == \"Athou\" && url.contains(\"other\")",
                })
        void uiGeneratedExpressionDoesNotMatch(String filter) throws FeedEntryFilterException {
            service.validateFilter(filter);
            Assertions.assertFalse(service.filterMatchesEntry(filter, entry));
        }
    }

    /** Anything the UI cannot generate is rejected */
    @Nested
    class UnsupportedOperators {

        @Test
        void allowedDeclarationsAndRuntimeFunctionsAreInSync() {
            Set<String> declarations =
                    FeedEntryFilteringService.ALLOWED_DECLARATIONS.stream().map(Enum::name).collect(Collectors.toSet());
            Set<String> runtimeFunctions =
                    FeedEntryFilteringService.ALLOWED_RUNTIME_FUNCTIONS.stream()
                            .map(Enum::name)
                            .collect(Collectors.toSet());

            // && and || are evaluated natively by the runtime and have no runtime function entry
            Set<String> expectedRuntimeFunctions = new HashSet<>(declarations);
            expectedRuntimeFunctions.removeAll(
                    Set.of(
                            CelStandardDeclarations.StandardFunction.LOGICAL_AND.name(),
                            CelStandardDeclarations.StandardFunction.LOGICAL_OR.name()));

            Assertions.assertEquals(expectedRuntimeFunctions, runtimeFunctions);
        }

        @ParameterizedTest
        @ValueSource(
                strings = {
                    // concatenation
                    "(title + title).contains(\"Merge\")",
                    "[title] + [title] == [title, title]",
                    // arithmetic
                    "1 + 1 == 2",
                    "2 - 1 == 1",
                    "2 * 2 == 4",
                    "4 / 2 == 2",
                    "5 % 2 == 1",
                    "-(1) == -1",
                    // ordering
                    "title < \"z\"",
                    "title <= \"z\"",
                    "title > \"a\"",
                    "title >= \"a\"",
                    // membership, size, indexing
                    "author in [\"Athou\", \"other\"]",
                    "title.size() == 38",
                    "size(title) == 38",
                    "[title][0] == title",
                    "{\"a\": title}[\"a\"] == title",
                    // conditional
                    "author == \"Athou\" ? true : false",
                    // conversions
                    "string(1) == \"1\"",
                    "bytes(title) == bytes(title)",
                    "int(\"1\") == 1",
                    "uint(1) == 1u",
                    "double(1) == 1.0",
                    "bool(\"true\")",
                    "dyn(title) == title",
                    "type(title) == string",
                    "timestamp(\"2020-01-01T00:00:00Z\") == timestamp(\"2020-01-01T00:00:00Z\")",
                    "duration(\"1s\") == duration(\"1s\")",
                    // macros
                    "has(title.foo)",
                    "[title, content].exists(x, x.contains(\"Merge\"))",
                    "[title, content].all(x, x.contains(\"Merge\"))",
                    "[title, content].exists_one(x, x.contains(\"Merge\"))",
                    "[title, content].map(x, x).size() == 2",
                    "[title, content].filter(x, x.contains(\"Merge\")).size() == 2",
                })
        void unsupportedOperatorIsRejected(String filter) {
            Assertions.assertThrows(FeedEntryFilterException.class, () -> service.validateFilter(filter), filter);
            Assertions.assertThrows(
                    FeedEntryFilterException.class, () -> service.filterMatchesEntry(filter, entry), filter);
        }

        @Test
        void oversizedRegexIsRejected() {
            String regex = "a{1000}".repeat(20);
            Assertions.assertThrows(
                    FeedEntryFilterException.class,
                    () -> service.filterMatchesEntry("title.matches(\"" + regex + "\")", entry));
        }

        @Test
        void exponentialConcatenationAgainstLargeContentIsRejected() {
            // 8 levels of content+content against a large body would build a 256x copy of the body
            // see GHSA-8pcp-52q9-99jp
            String expression = "content";
            for (int i = 0; i < 8; i++) {
                expression = "(" + expression + " + " + expression + ")";
            }
            String filter = expression + ".contains(\"B\")";
            entry.getContent().setContent("A".repeat(1_000_000));

            Assertions.assertThrows(FeedEntryFilterException.class, () -> service.validateFilter(filter));
            Assertions.assertThrows(FeedEntryFilterException.class, () -> service.filterMatchesEntry(filter, entry));
        }
    }

    @Nested
    class Sandbox {

        @Test
        void sandboxBlocksSystemPropertyAccess() {
            Assertions.assertThrows(
                    FeedEntryFilterException.class,
                    () -> service.filterMatchesEntry("java.lang.System.getProperty(\"user.home\")", entry));
        }

        @Test
        void sandboxBlocksRuntimeExec() {
            Assertions.assertThrows(
                    FeedEntryFilterException.class,
                    () -> service.filterMatchesEntry("java.lang.Runtime.getRuntime().exec(\"calc\")", entry));
        }

        @Test
        void sandboxBlocksProcessBuilder() {
            Assertions.assertThrows(
                    FeedEntryFilterException.class,
                    () -> service.filterMatchesEntry("new java.lang.ProcessBuilder(\"cmd\").start()", entry));
        }

        @Test
        void sandboxBlocksClassLoading() {
            Assertions.assertThrows(
                    FeedEntryFilterException.class,
                    () -> service.filterMatchesEntry("java.lang.Class.forName(\"java.lang.Runtime\")", entry));
        }

        @Test
        void sandboxBlocksReflection() {
            Assertions.assertThrows(
                    FeedEntryFilterException.class,
                    () -> service.filterMatchesEntry("title.getClass().getMethods()", entry));
        }

        @Test
        void sandboxBlocksFileAccess() {
            Assertions.assertThrows(
                    FeedEntryFilterException.class,
                    () -> service.filterMatchesEntry("new java.io.File(\"/etc/passwd\").exists()", entry));
        }

        @Test
        void sandboxBlocksFileRead() {
            Assertions.assertThrows(
                    FeedEntryFilterException.class,
                    () ->
                            service.filterMatchesEntry(
                                    "java.nio.file.Files.readString(java.nio.file.Paths.get(\"/etc/passwd\"))", entry));
        }

        @Test
        void sandboxBlocksNetworkAccess() {
            Assertions.assertThrows(
                    FeedEntryFilterException.class,
                    () -> service.filterMatchesEntry("new java.net.URL(\"http://evil.com\").openConnection()", entry));
        }

        @Test
        void sandboxBlocksScriptEngine() {
            Assertions.assertThrows(
                    FeedEntryFilterException.class,
                    () ->
                            service.filterMatchesEntry(
                                    "new javax.script.ScriptEngineManager().getEngineByName(\"js\").eval(\"1+1\")",
                                    entry));
        }

        @Test
        void sandboxBlocksThreadCreation() {
            Assertions.assertThrows(
                    FeedEntryFilterException.class,
                    () -> service.filterMatchesEntry("new java.lang.Thread().start()", entry));
        }

        @Test
        void sandboxBlocksEnvironmentVariableAccess() {
            Assertions.assertThrows(
                    FeedEntryFilterException.class,
                    () -> service.filterMatchesEntry("java.lang.System.getenv(\"PATH\")", entry));
        }

        @Test
        void sandboxBlocksExitCall() {
            Assertions.assertThrows(
                    FeedEntryFilterException.class,
                    () -> service.filterMatchesEntry("java.lang.System.exit(0)", entry));
        }

        @Test
        void sandboxBlocksUndeclaredVariables() {
            Assertions.assertThrows(
                    FeedEntryFilterException.class,
                    () -> service.filterMatchesEntry("unknownVariable == \"test\"", entry));
        }

        @Test
        void sandboxBlocksMethodInvocationOnStrings() {
            Assertions.assertThrows(
                    FeedEntryFilterException.class, () -> service.filterMatchesEntry("title.toCharArray()", entry));
        }

        @Test
        void sandboxBlocksArbitraryJavaMethodCalls() {
            Assertions.assertThrows(
                    FeedEntryFilterException.class, () -> service.filterMatchesEntry("title.getBytes()", entry));
        }

        @Test
        void sandboxOnlyAllowsDeclaredVariables() {
            Assertions.assertThrows(FeedEntryFilterException.class, () -> service.filterMatchesEntry("System", entry));
        }

        @Test
        void sandboxBlocksConstructorCalls() {
            Assertions.assertThrows(
                    FeedEntryFilterException.class, () -> service.filterMatchesEntry("new String(\"test\")", entry));
        }

        @Test
        void sandboxBlocksStaticMethodCalls() {
            Assertions.assertThrows(
                    FeedEntryFilterException.class, () -> service.filterMatchesEntry("String.valueOf(123)", entry));
        }

        @Test
        void sandboxBlocksLambdaExpressions() {
            Assertions.assertThrows(
                    FeedEntryFilterException.class, () -> service.filterMatchesEntry("() -> true", entry));
        }

        @Test
        void sandboxBlocksObjectInstantiation() {
            Assertions.assertThrows(
                    FeedEntryFilterException.class, () -> service.filterMatchesEntry("java.util.HashMap{}", entry));
        }
    }
}
