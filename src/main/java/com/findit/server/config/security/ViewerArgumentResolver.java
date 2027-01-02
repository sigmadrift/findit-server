package com.findit.server.config.security;

import com.findit.server.application.auth.AdminAccess;
import com.findit.server.domain.user.Viewer;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.MethodParameter;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/** 컨트롤러의 {@link Viewer} 인자를 채운다. {@link JwtAuthenticationFilter} 가 인증한 요청만 로그인한 사용자다. */
public class ViewerArgumentResolver implements HandlerMethodArgumentResolver {

    private final ObjectProvider<AdminAccess> adminAccess;

    public ViewerArgumentResolver(ObjectProvider<AdminAccess> adminAccess) {
        this.adminAccess = adminAccess;
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.getParameterType().equals(Viewer.class);
    }

    @Override
    public Viewer resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                  NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getDetails() instanceof JwtAuthenticationFilter.Token token) {
            return adminAccess.getObject().viewer(authentication.getName(), token.version());
        }
        return Viewer.GUEST;
    }
}
