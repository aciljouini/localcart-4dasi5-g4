package tn.esprit.userservice.config;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a {@code String} controller parameter that receives the acting user's id,
 * resolved centrally by {@code CurrentUserArgumentResolver} from the
 * {@code X-User-Id} request header (Requirements 2.1, 2.2).
 *
 * <p>Controllers declare {@code @CurrentUserId String currentUserId}; they never read
 * {@code HttpServletRequest} directly. Replacing the header mechanism with a JWT-based
 * one changes only the resolver, not the controllers.
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
public @interface CurrentUserId {
}
