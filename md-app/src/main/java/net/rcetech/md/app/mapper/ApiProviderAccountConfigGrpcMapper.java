package net.rcetech.md.app.mapper;

import com.google.protobuf.BoolValue;
import com.google.protobuf.Int32Value;
import org.springframework.stereotype.Component;
import net.rcetech.md.app.grpc.generated.ApiMerchantConfigItemGrpc;
import net.rcetech.md.app.grpc.generated.UpdateApiMerchantConfigItemGrpc;
import net.rcetech.md.meta.dto.ApiProviderAccountConfigDTO;
import net.rcetech.md.meta.dto.UpdateApiProviderAccountConfigDTO;
import net.rcetech.md.meta.enums.FiatCurrency;
import net.rcetech.md.meta.provider.ProviderAccountCatalog;
import net.rcetech.md.meta.provider.ProviderAccountSpec;

@Component
public class ApiProviderAccountConfigGrpcMapper {

    public ApiMerchantConfigItemGrpc mapToGrpcApiMerchantConfigItem(ApiProviderAccountConfigDTO dto) {
        ApiMerchantConfigItemGrpc.Builder builder = ApiMerchantConfigItemGrpc.newBuilder()
                .setId(dto.id())
                .setIsOn(BoolValue.of(dto.isOn()));

        if (dto.merchant() != null) {
            ProviderAccountSpec spec = ProviderAccountCatalog.of(dto.merchant());
            builder.setMerchant(dto.merchant().name());
            builder.setCurrency(spec.currency().name());
            builder.setFamily(spec.provider().name());
        }
        if (dto.maxAmount() != null) {
            builder.setMaxAmount(Int32Value.of(dto.maxAmount()));
        }
        if (dto.minAmount() != null) {
            builder.setMinAmount(Int32Value.of(dto.minAmount()));
        }
        if (dto.merchantOrder() != null) {
            builder.setMerchantOrder(Int32Value.of(dto.merchantOrder()));
        }
        return builder.build();
    }

    public UpdateApiProviderAccountConfigDTO mapToUpdateMerchantConfigDTO(UpdateApiMerchantConfigItemGrpc grpcRequest) {
        UpdateApiProviderAccountConfigDTO request = new UpdateApiProviderAccountConfigDTO();
        request.setId(grpcRequest.getId());
        if (grpcRequest.hasIsOn()) {
            request.setIsOn(grpcRequest.getIsOn().getValue());
        }
        if (grpcRequest.hasMaxAmount()) {
            request.setMaxAmount(grpcRequest.getMaxAmount().getValue());
        }
        if (grpcRequest.hasMinAmount()) {
            request.setMinAmount(grpcRequest.getMinAmount().getValue());
        }
        if (grpcRequest.hasNewOrder()) {
            request.setNewOrder(grpcRequest.getNewOrder().getValue());
        }
        if (grpcRequest.hasSwap()) {
            request.setSwap(grpcRequest.getSwap().getValue());
        }
        if (grpcRequest.hasOwnerFiatCurrency()) {
            request.setOwnerFiatCurrency(grpcRequest.getOwnerFiatCurrency());
        }
        if (grpcRequest.hasOwnerId()) {
            request.setOwnerId(grpcRequest.getOwnerId());
        }
        return request;
    }

}
