package tn.esprit.userservice.config;

import org.springframework.core.MethodParameter;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import tn.esprit.userservice.exception.MissingCurrentUserException;

import java.util.List;

/**
 * Single point of current-user resolution (Requirements 2.1, 2.2, 2.4).
 *
 * <p>Resolves any {@code @CurrentUserId String} controller parameter from the
 * {@code X-User-Id} request header and throws {@link MissingCurrentUserException}
 * (rendered as a 400 ProblemDetail) when the header is absent or blank. Because this
 * class also implements {@link WebMvcConfigurer} and registers itself in
 * {@link #addArgumentResolvers(List)}, it is the only registration point — no separate
 * {@code WebMvcConfig} is needed. Swapping the header for a JWT {@code sub} claim later
 * touches this class alone; controllers keep using {@code @CurrentUserId String}.
 */
@Component
public class CurrentUserArgumentResolver implements HandlerMethodArgumentResolver, WebMvcConfigurer {

    private static final String HEADER = "X-User-Id";

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.hasParameterAnnotation(CurrentUserId.class)
                && String.class.equals(parameter.getParameterType());
    }

    @Override
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                  NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
        String id = webRequest.getHeader(HEADER);
        if (id == null || id.isBlank()) {
            throw new MissingCurrentUserException(HEADER);
        }
        return id;
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(this);
    }
}
