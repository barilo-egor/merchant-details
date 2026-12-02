package net.rcetech.md.domain.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "merchant_success_status")
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ProviderSuccessStatus {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "merchant_success_status_seq")
    @SequenceGenerator(name = "merchant_success_status_seq", sequenceName = "merchant_success_status_seq", allocationSize = 50)
    private Long id;

    private String status;
}
