package net.rcetech.md.domain.entity;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Соответствие client_id мерчанта -> наш id (OrderCreationRequest.userId).
 * Строки с client_id заводятся вручную с пустым user_id; при первом обращении
 * пользователя под него занимается свободная строка. Одна таблица на все
 * площадки с client_id, разбиение по merchant.
 */
@Entity
@Table(name = "merchant_client_id")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProviderClientId {

    @EmbeddedId
    private ProviderClientIdId id;

    @Column
    private String userId;
}
