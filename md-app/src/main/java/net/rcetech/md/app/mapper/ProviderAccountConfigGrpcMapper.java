package net.rcetech.md.app.mapper;

import com.google.protobuf.Int32Value;
import com.google.protobuf.Int64Value;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;
import net.rcetech.md.app.grpc.generated.*;
import net.rcetech.md.integrations.platform.PlatformRegistry;
import net.rcetech.md.meta.provider.ProviderAccountCatalog;
import net.rcetech.md.meta.provider.ProviderAccountSpec;
import net.rcetech.md.meta.projection.ProviderAccountConfigProjection;
import net.rcetech.md.meta.projection.ProviderSuccessStatusProjection;

@Component
public class ProviderAccountConfigGrpcMapper {

    private final PlatformRegistry platformRegistry;

    public ProviderAccountConfigGrpcMapper(PlatformRegistry platformRegistry) {
        this.platformRegistry = platformRegistry;
    }

    public MerchantConfigDTOGrpc mapToGrpcDto(ProviderAccountConfigProjection dto) {
        MerchantConfigDTOGrpc.Builder builder = MerchantConfigDTOGrpc.newBuilder()
                .setId(dto.getId())
                .setIsOn(dto.getIsOn() != null && dto.getIsOn())
                .setIsAutoWithdrawalOn(dto.getIsAutoWithdrawalOn() != null && dto.getIsAutoWithdrawalOn());

        if (dto.getMerchant() != null) {
            ProviderAccountSpec spec = ProviderAccountCatalog.of(dto.getMerchant());
            builder.setMerchant(dto.getMerchant().name());
            builder.setCurrency(spec.currency().name());
            builder.setFamily(spec.provider().name());
        }
        if (dto.getMaxAmount() != null) {
            builder.setMaxAmount(Int32Value.of(dto.getMaxAmount()));
        }
        if (dto.getMinAmount() != null) {
            builder.setMinAmount(Int32Value.of(dto.getMinAmount()));
        }
        if (dto.getMerchantOrder() != null) {
            builder.setMerchantOrder(Int32Value.of(dto.getMerchantOrder()));
        }
        if (dto.getGroupChatId() != null) {
            builder.setGroupChatId(Int64Value.of(dto.getGroupChatId()));
        }
        if (dto.getMerchant() != null) {
            builder.addAllStatuses(platformRegistry.statuses(dto.getMerchant()).stream()
                    .map(s -> MerchantOrderStatusGrpc.newBuilder()
                            .setName(s.name())
                            .setDescription(s.getDescription())
                            .build())
                    .toList());
        }
        if (dto.getSuccessStatuses() != null) {
            builder.addAllSuccessStatuses(dto.getSuccessStatuses().stream()
                    .map(ProviderSuccessStatusProjection::getStatus)
                    .toList());
        }
        if (dto.getMerchant() != null) {
            builder.addAllMethods(platformRegistry.methods(dto.getMerchant()).stream()
                    .map(m -> MerchantMethodGrpc.newBuilder()
                            .setName(m.name())
                            .setDescription(m.getDescription())
                            .build())
                    .toList());
        }
        if (dto.getConfirmConfigs() != null) {
            builder.addAllConfirmConfigs(dto.getConfirmConfigs().stream()
                    .map(c -> AutoConfirmConfigDTOGrpc.newBuilder()
                            .setCryptoCurrency(c.getCryptoCurrency().name())
                            .setAutoConfirmType(c.getAutoConfirmType().name())
                            .setDeliveryType(c.getDeliveryType().name())
                            .build())
                    .toList());
        }
        if (dto.getMinDealsCount() != null) {
            builder.setMinDealsCount(dto.getMinDealsCount());
        }
        if (dto.getRequiredReceipt() != null) {
            builder.setRequiredReceipt(dto.getRequiredReceipt().name());
        }
        return builder.build();
    }

    public Pageable createPageable(PaginationGrpc pagination) {
        int page = Math.max(pagination.getPage(), 0);
        int size = pagination.getSize() > 0 ? pagination.getSize() : 20;
        return PageRequest.of(page, size, parseSort(pagination.getSort()));
    }

    private Sort parseSort(String sortString) {
        if (StringUtils.isBlank(sortString)) {
            return Sort.unsorted();
        }
        String[] orders = sortString.split(";");
        java.util.List<Sort.Order> sortOrders = new java.util.ArrayList<>();
        for (String orderStr : orders) {
            String[] parts = orderStr.split(",");
            if (parts.length > 0 && StringUtils.isNotBlank(parts[0])) {
                String property = parts[0].trim();
                Sort.Direction direction = (parts.length > 1 && "desc".equalsIgnoreCase(parts[1].trim()))
                        ? Sort.Direction.DESC
                        : Sort.Direction.ASC;
                sortOrders.add(new Sort.Order(direction, property));
            }
        }
        return sortOrders.isEmpty() ? Sort.unsorted() : Sort.by(sortOrders);
    }

}
