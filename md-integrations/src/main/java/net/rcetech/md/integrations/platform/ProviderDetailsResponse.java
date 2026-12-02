package net.rcetech.md.integrations.platform;

public interface ProviderDetailsResponse {

    ValidationResult validate();

    boolean hasDetails();
}
