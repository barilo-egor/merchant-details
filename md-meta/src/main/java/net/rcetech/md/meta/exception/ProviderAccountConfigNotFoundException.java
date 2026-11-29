package net.rcetech.md.meta.exception;

/**
 * Пробрасывается в случае, если запрошенный {@link net.rcetech.md.domain.entity.ProviderAccountConfig} не был найден
 */
public class ProviderAccountConfigNotFoundException extends RuntimeException {
    public ProviderAccountConfigNotFoundException(String message) {
        super(message);
    }
}
