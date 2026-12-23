package com.commafeed.security.identity;

import com.commafeed.backend.dao.UnitOfWork;
import com.commafeed.backend.dao.UserDAO;
import com.commafeed.backend.model.User;
import com.commafeed.backend.model.UserRole.Role;
import com.commafeed.backend.service.UserService;
import com.commafeed.backend.service.internal.PostLoginActivities;

import io.quarkus.security.AuthenticationFailedException;
import io.quarkus.security.identity.AuthenticationRequestContext;
import io.quarkus.security.identity.SecurityIdentity;
import io.quarkus.security.identity.request.TrustedAuthenticationRequest;
import io.smallrye.mutiny.Uni;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

class TrustedIdentityProviderTest {

    private final UnitOfWork unitOfWork = Mockito.mock(UnitOfWork.class);
    private final UserService userService = Mockito.mock(UserService.class);
    private final UserDAO userDAO = Mockito.mock(UserDAO.class);
    private final PostLoginActivities postLoginActivities = Mockito.mock(PostLoginActivities.class);
    private final AuthenticationRequestContext context = Mockito.mock(AuthenticationRequestContext.class);
    private final TrustedIdentityProvider provider =
            new TrustedIdentityProvider(unitOfWork, userService, userDAO, postLoginActivities);

    private final AtomicInteger transactions = new AtomicInteger();
    private final User user = new User();

    @BeforeEach
    void init() throws Exception {
        user.setId(1L);
        user.setSessionVersion(2);
        Mockito.when(userDAO.findById(1L)).thenReturn(user);
        Mockito.when(userService.getRoles(user)).thenReturn(Set.of(Role.USER));

        Mockito.when(unitOfWork.call(ArgumentMatchers.any()))
                .thenAnswer(inv -> {
                    transactions.incrementAndGet();
                    return inv.<Callable<?>>getArgument(0).call();
                });
        Mockito.doAnswer(
                        inv -> {
                            transactions.incrementAndGet();
                            inv.<Runnable>getArgument(0).run();
                            return null;
                        })
                .when(unitOfWork)
                .run(ArgumentMatchers.any());

        Mockito.when(context.runBlocking(ArgumentMatchers.any()))
                .thenAnswer(inv -> Uni.createFrom().item(inv.<Supplier<SecurityIdentity>>getArgument(0)));
    }

    @Test
    void authenticatesInASingleTransaction() {
        SecurityIdentity identity = authenticate("1:2");

        Assertions.assertEquals("1:2", identity.getPrincipal().getName());
        Assertions.assertEquals(Set.of("USER"), identity.getRoles());
        Mockito.verify(postLoginActivities).executeFor(user);
        Assertions.assertEquals(1, transactions.get());
    }

    @Test
    void rejectsUnknownUser() {
        Assertions.assertThrows(AuthenticationFailedException.class, () -> authenticate("3:0"));
        Mockito.verifyNoInteractions(postLoginActivities);
    }

    @Test
    void rejectsDisabledUser() {
        user.setDisabled(true);

        Assertions.assertThrows(AuthenticationFailedException.class, () -> authenticate("1:2"));
        Mockito.verifyNoInteractions(postLoginActivities);
    }

    @Test
    void rejectsInvalidatedSession() {
        Assertions.assertThrows(AuthenticationFailedException.class, () -> authenticate("1:1"));
        Mockito.verifyNoInteractions(postLoginActivities);
    }

    private SecurityIdentity authenticate(String principal) {
        return provider.authenticate(new TrustedAuthenticationRequest(principal), context).await().indefinitely();
    }
}
