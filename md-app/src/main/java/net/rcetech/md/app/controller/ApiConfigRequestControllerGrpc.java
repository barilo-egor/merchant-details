package net.rcetech.md.app.controller;

import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.grpc.server.service.GrpcService;
import org.springframework.util.StringUtils;
import net.rcetech.md.app.grpc.generated.*;
import net.rcetech.md.meta.dto.ApiProviderAccountConfigDTO;
import net.rcetech.md.meta.exception.ProviderCurrencyMismatchException;
import net.rcetech.md.app.mapper.ApiProviderAccountConfigGrpcMapper;
import net.rcetech.md.domain.service.ApiProviderAccountConfigService;

import java.util.List;
import java.util.UUID;

@Slf4j
@GrpcService
public class ApiConfigRequestControllerGrpc extends ApiMerchantConfigServiceGrpc.ApiMerchantConfigServiceImplBase {

    private final ApiProviderAccountConfigService apiMerchantConfigService;

    private final ApiProviderAccountConfigGrpcMapper mapper;

    public ApiConfigRequestControllerGrpc(ApiProviderAccountConfigService apiMerchantConfigService,
                                          ApiProviderAccountConfigGrpcMapper mapper) {
        this.apiMerchantConfigService = apiMerchantConfigService;
        this.mapper = mapper;
    }

    @Override
    public void findAll(FindAllApiMerchantConfigsRequestGrpc request,
                        StreamObserver<FindAllApiMerchantConfigsResponseGrpc> responseObserver) {
        try (var ignored = MDC.putCloseable("logDest", "api")) {
            UUID ownerId;
            try {
                ownerId = parseOwnerId(request.getOwnerId());
            } catch (IllegalArgumentException e) {
                log.error("Некорректный ownerId в запросе получения конфигов мерчантов: '{}'", request.getOwnerId(), e);
                responseObserver.onError(Status.INVALID_ARGUMENT
                        .withDescription("Invalid ownerId: " + request.getOwnerId())
                        .asRuntimeException());
                return;
            }

            List<ApiMerchantConfigItemGrpc> configList = apiMerchantConfigService.findAllAndCreateIfNotExist(ownerId).stream()
                    .map(mapper::mapToGrpcApiMerchantConfigItem)
                    .toList();

            FindAllApiMerchantConfigsResponseGrpc response = FindAllApiMerchantConfigsResponseGrpc.newBuilder()
                    .addAllConfigs(configList)
                    .build();

            responseObserver.onNext(response);
            responseObserver.onCompleted();
        }
    }

    private UUID parseOwnerId(String ownerId) {
        if (!StringUtils.hasText(ownerId)) {
            throw new IllegalArgumentException("Owner id is empty");
        }
        return UUID.fromString(ownerId);
    }

    @Override
    public void update(UpdateApiMerchantConfigItemGrpc request,
                       StreamObserver<ApiMerchantConfigItemGrpc> responseObserver) {
        try (var ignored = MDC.putCloseable("logDest", "api")) {
            ApiProviderAccountConfigDTO updated;
            try {
                updated = apiMerchantConfigService.update(mapper.mapToUpdateMerchantConfigDTO(request));
            } catch (ProviderCurrencyMismatchException e) {
                log.error("Отклонено включение мерчанта: несовпадение валюты владельца и мерчанта: {}", e.getMessage());
                responseObserver.onError(Status.FAILED_PRECONDITION.withDescription(e.getMessage()).asRuntimeException());
                return;
            } catch (IllegalArgumentException e) {
                responseObserver.onError(Status.INVALID_ARGUMENT.withDescription(e.getMessage()).asRuntimeException());
                return;
            }

            responseObserver.onNext(mapper.mapToGrpcApiMerchantConfigItem(updated));
            responseObserver.onCompleted();
        }
    }

}
