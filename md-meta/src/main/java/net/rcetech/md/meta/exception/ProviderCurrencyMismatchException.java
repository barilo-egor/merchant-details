package net.rcetech.md.meta.exception;

/**
 * Попытка включить мерчанта владельцу с другой валютой.
 * Текст ошибки показывается сотруднику в админке.
 */
public class ProviderCurrencyMismatchException extends RuntimeException {

    public ProviderCurrencyMismatchException(String message) {
        super(message);
    }
}
