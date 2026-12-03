package com.library.support;

import com.library.common.security.CurrentUser;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.test.context.support.WithSecurityContextFactory;

/** Builds the security context for {@link WithLibraryUser}, the same way the JWT filter (F01) will. */
public class WithLibraryUserSecurityContextFactory implements WithSecurityContextFactory<WithLibraryUser> {

    @Override
    public SecurityContext createSecurityContext(WithLibraryUser annotation) {
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new CurrentUser(annotation.id(), annotation.role()).toAuthentication());
        return context;
    }
}
