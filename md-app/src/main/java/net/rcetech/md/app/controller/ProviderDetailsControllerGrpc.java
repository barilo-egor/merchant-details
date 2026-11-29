package net.rcetech.md.app.controller;

import com.google.protobuf.Empty;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.grpc.server.service.GrpcService;
import tgb.cryptoexchange.commons.enums.ProviderAccount;
import net.rcetech.md.app.grpc.generated.*;
import net.rcetech.md.meta.constants.Metrics;
import net.rcetech.md.meta.constants.VariableType;
import net.rcetech.md.integrations.platform.CancelOrderRequest;
import net.rcetech.md.meta.dto.UpdateProviderAccountConfigDTO;
import net.rcetech.md.meta.projection.ProviderAccountConfigProjection;
import net.rcetech.md.meta.enums.ConfigType;
import net.rcetech.md.app.mapper.ProviderAccountConfigGrpcMapper;
import net.rcetech.md.meta.enums.RequiredReceipt;
import net.rcetech.md.domain.service.ProviderAccountConfigService;
import net.rcetech.md.integrations.platform.PlatformService;
import net.rcetech.md.domain.service.VariableService;
import net.rcetech.md.app.util.GrpcMapUtils;

import java.util.List;

import static net.rcetech.md.app.util.GrpcMapUtils.mapToMerchantConfigFilter;

@Slf4j
@GrpcService
public class ProviderDetailsControllerGrpc extends MerchantDetailsServiceGrpc.MerchantDetailsServiceImplBase {

    private final PlatformService platformService;

    private final ProviderAccountConfigService merchantConfigService;

    private final VariableService variableService;

    private final MeterRegistry meterRegistry;

    private final ProviderAccountConfigGrpcMapper mapper;

    public ProviderDetailsControllerGrpc(PlatformService platformService,
                                         ProviderAccountConfigService merchantConfigService, VariableService variableService,
                                         MeterRegistry meterRegistry, ProviderAccountConfigGrpcMapper mapper) {
        this.platformService = platformService;
        this.merchantConfigService = merchantConfigService;
        this.variableService = variableService;
        this.meterRegistry = meterRegistry;
        this.mapper = mapper;
    }

    @Override
    public void cancelOrder(CancelOrderRequestGrpc request, StreamObserver<Empty> responseObserver) {
        ProviderAccount merchant = ProviderAccount.valueOf(request.getMerchant());
        CancelOrderRequest domainRequest = new CancelOrderRequest();
        domainRequest.setOrderId(request.getOrderId());
        domainRequest.setMethod(request.getMethod());

        platformService.cancelOrder(merchant, domainRequest);

        responseObserver.onNext(Empty.newBuilder().build());
        responseObserver.onCompleted();
    }

    @Override
    public void getConfig(MerchantConfigRequestGrpc request,
                          StreamObserver<MerchantConfigResponseGrpc> responseObserver) {
        Pageable pageable = mapper.createPageable(request.getPagination());
        Page<ProviderAccountConfigProjection> page = merchantConfigService.findAll(mapToMerchantConfigFilter(request), pageable,
                ProviderAccountConfigProjection.class);

        List<MerchantConfigDTOGrpc> grpcData = page.getContent().stream()
                .map(mapper::mapToGrpcDto)
                .toList();

        MerchantConfigResponseGrpc response = MerchantConfigResponseGrpc.newBuilder()
                .setSuccess(true)
                .addAllData(grpcData)
                .setTotalCount(page.getTotalElements())
                .build();

        responseObserver.onNext(response);
        responseObserver.onCompleted();
    }

    @Override
    public void updateConfig(UpdateMerchantConfigRequestGrpc request, StreamObserver<Empty> responseObserver) {
        UpdateProviderAccountConfigDTO.UpdateProviderAccountConfigDTOBuilder builder = UpdateProviderAccountConfigDTO.builder().id(request.getId());
        for (String path : request.getUpdateMask().getPathsList()) {
            switch (path) {
                case "is_on":
                    builder.isOn(request.getIsOn().getValue());
                    break;
                case "is_auto_withdrawal_on":
                    builder.isAutoWithdrawalOn(request.getIsAutoWithdrawalOn().getValue());
                    break;
                case "success_statuses":
                    builder.successStatuses(request.getSuccessStatusesList());
                    break;
                case "max_amount":
                    builder.maxAmount(request.getMaxAmount().getValue());
                    break;
                case "min_amount":
                    builder.minAmount(request.getMinAmount().getValue());
                    break;
                case "group_chat_id":
                    builder.groupChatId(request.getGroupChatId().getValue());
                    break;
                case "required_receipt":
                    builder.requiredReceipt(RequiredReceipt.valueOf(request.getRequiredReceipt()));
                    break;
                case "confirm_configs":
                    builder.confirmConfigs(request.getConfirmConfigsList().stream()
                            .map(GrpcMapUtils::mapToAutoConfirmConfigDTO)
                            .toList());
                    break;
                case "min_deals_count":
                    builder.minDealsCount(request.getMinDealsCount());
                    break;
            }
        }
        merchantConfigService.update(builder.build());

        responseObserver.onNext(Empty.newBuilder().build());
        responseObserver.onCompleted();
    }

    @Override
    public void getAllGroupChatIds(Empty request, StreamObserver<GroupChatIdsResponseGrpc> responseObserver) {
        List<Long> result = merchantConfigService.findAllGroupChatIds();
        GroupChatIdsResponseGrpc response = GroupChatIdsResponseGrpc.newBuilder()
                .addAllGroupChatIds(result)
                .build();
        responseObserver.onNext(response);
        responseObserver.onCompleted();
    }

    @Override
    public void deleteConfigField(DeleteConfigFieldRequestGrpc request, StreamObserver<Empty> responseObserver) {
        Long id = request.getId();
        String fieldName = request.getFieldName();

        merchantConfigService.deleteField(id, fieldName);

        responseObserver.onNext(Empty.newBuilder().build());
        responseObserver.onCompleted();
    }

    @Override
    public void updateOrder(UpdateOrderRequestGrpc request, StreamObserver<Empty> responseObserver) {
        ProviderAccount merchantFirst = ProviderAccount.valueOf(request.getMerchantFirst());
        if (request.hasMerchantSecond()) {
            ProviderAccount merchantSecond = ProviderAccount.valueOf(request.getMerchantSecond().getValue());
            merchantConfigService.changeOrder(merchantFirst, merchantSecond);
        } else if (request.hasNewOrder()) {
            merchantConfigService.changeOrder(merchantFirst, request.getNewOrder().getValue());
        }
        responseObserver.onNext(Empty.newBuilder().build());
        responseObserver.onCompleted();
    }

    @Override
    public void merchantsByMinDealsCount(MerchantsByMinDealsCountRequestGrpc request, StreamObserver<MerchantsByMinDealsCountResponseGrpc> responseObserver) {
        List<ProviderAccount> merchants = merchantConfigService.findMerchantsByMinDealsCount(request.getMinDealsCount());

        responseObserver.onNext(MerchantsByMinDealsCountResponseGrpc
                .newBuilder()
                .addAllMerchants(merchants.stream().map(ProviderAccount::name).toList())
                .build());
        responseObserver.onCompleted();
    }

    @Override
    public void getVariable(GetVariableRequestGrpc request, StreamObserver<VariableDTOGrpc> responseObserver) {
        VariableType type = VariableType.valueOf(request.getVariableType().name());
        var entity = variableService.findByTypeAndConfigType(type, ConfigType.valueOf(request.getConfigType().name()));

        VariableDTOGrpc response = VariableDTOGrpc.newBuilder()
                .setType(VariableTypeGrpc.valueOf(type.name()))
                .setValue(entity.getValue())
                .build();

        responseObserver.onNext(response);
        responseObserver.onCompleted();
    }

    @Override
    public void updateVariable(UpdateVariableRequestGrpc request, StreamObserver<Empty> responseObserver) {
        VariableType type = VariableType.valueOf(request.getVariableType().name());
        String newValue = request.getValue();
        variableService.update(type, ConfigType.valueOf(request.getConfigType().name()), newValue);

        responseObserver.onNext(Empty.newBuilder().build());
        responseObserver.onCompleted();
    }

    @Override
    public void sendReceipt(SendReceiptRequestGrpc request, StreamObserver<Empty> responseObserver) {
        try {
            ProviderAccount merchant = ProviderAccount.valueOf(request.getMerchant());
            platformService.sendReceipt(
                    merchant,
                    request.getOrderId(),
                    request.getReceiptData().toByteArray(),
                    request.getFileName()
            );

            responseObserver.onNext(Empty.newBuilder().build());
            responseObserver.onCompleted();

        } catch (Exception e) {
            log.error("Ошибка в gRPC методе sendReceipt: {}", e.getMessage(), e);
            responseObserver.onError(Status.INTERNAL
                    .withDescription("Ошибка обработки чека: " + e.getMessage())
                    .asRuntimeException());
        }
    }

    @Override
    public void requisiteIssuanceFailure(RequisiteIssuanceFailureGrpc request,
                                         StreamObserver<RequisiteFailureResponseGrpc> responseObserver) {
        Counter counter = meterRegistry.find(Metrics.GET_DETAILS_RESULT)
                .tag(Metrics.TAG_STATUS, "empty")
                .tag("initiatorApp", request.getInitiatorApp())
                .tag("date", request.getDate())
                .counter();
        int count = counter == null ? 0 : (int) counter.count();
        RequisiteFailureResponseGrpc response = RequisiteFailureResponseGrpc.newBuilder()
                .setCount(count)
                .build();

        responseObserver.onNext(response);
        responseObserver.onCompleted();
    }

}
