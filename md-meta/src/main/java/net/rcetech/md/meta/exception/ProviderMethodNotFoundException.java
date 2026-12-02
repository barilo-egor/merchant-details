package net.rcetech.md.meta.exception;

/**
 * Пробрасывается в случае, если при создании сделки не удалось определить метод мерчанта.
 */
public class ProviderMethodNotFoundException extends RuntimeException {

  public ProviderMethodNotFoundException(String message) {
    super(message);
  }
}
