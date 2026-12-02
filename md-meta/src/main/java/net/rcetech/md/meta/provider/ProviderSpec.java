package net.rcetech.md.meta.provider;

/**
 * Свойства уровня провайдера (семейства кабинетов): платформа (движок API), на которой
 * работает провайдер, и общие для всех его кабинетов особенности (например, сумма в минорных единицах).
 */
public record ProviderSpec(Platform platform, boolean amountMinorUnits) {
}
