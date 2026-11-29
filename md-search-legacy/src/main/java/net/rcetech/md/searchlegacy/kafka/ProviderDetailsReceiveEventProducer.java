package net.rcetech.md.searchlegacy.kafka;

import net.rcetech.md.searchlegacy.details.DetailsRequest;
import net.rcetech.md.integrations.platform.DetailsResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import tgb.cryptoexchange.commons.enums.ProviderAccount;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Service
@Profile({"!kafka-disabled"})
public class ProviderDetailsReceiveEventProducer {

    private final KafkaTemplate<String, ProviderDetailsReceiveEvent> kafkaTemplate;

    private final String receiveEventTopicName;

    public ProviderDetailsReceiveEventProducer(KafkaTemplate<String, ProviderDetailsReceiveEvent> kafkaTemplate,
                                               @Value("${kafka.topic.merchant-details.receive}") String receiveEventTopicName) {
        this.kafkaTemplate = kafkaTemplate;
        this.receiveEventTopicName = receiveEventTopicName;
    }

    public void put(ProviderAccount merchant, String merchantMethod, DetailsRequest detailsRequest, DetailsResponse detailsResponse) {
        ProviderDetailsReceiveEvent event = new ProviderDetailsReceiveEvent();
        event.setOperationId(Objects.nonNull(detailsRequest.getId()) ? detailsRequest.getId() : null);
        event.setActorId(Objects.nonNull(detailsRequest.getUserId()) ? detailsRequest.getUserId() : null);
        event.setOperationId(detailsRequest.getId());
        event.setActorId(detailsRequest.getUserId());
        event.setInitiatorApp(detailsRequest.getInitiatorApp());
        event.setCreatedAt(Instant.now());
        event.setMerchant(merchant.name());
        event.setMerchantOrderId(detailsResponse.getMerchantOrderId());
        event.setRequestedAmount(detailsRequest.getAmount());
        event.setMerchantAmount(detailsResponse.getAmount());
        event.setMethod(merchantMethod);
        event.setDetails(detailsResponse.getFullDetails());
        event.setPaymentLink(detailsResponse.getQr());
        kafkaTemplate.send(receiveEventTopicName, UUID.randomUUID().toString(), event);
    }
}
