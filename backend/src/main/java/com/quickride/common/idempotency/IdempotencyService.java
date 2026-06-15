package com.quickride.common.idempotency;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.function.Supplier;

@Service
@RequiredArgsConstructor
public class IdempotencyService {

    private final IdempotencyRecordRepository repository;
    private final ObjectMapper objectMapper;

    @Transactional
    public <T> T execute(String idempotencyKey, String resourceType, Class<T> responseType, Supplier<T> action) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            return action.get();
        }

        Optional<IdempotencyRecord> existing = repository.findByIdempotencyKey(idempotencyKey);
        if (existing.isPresent()) {
            try {
                return objectMapper.readValue(existing.get().getResponseBody(), responseType);
            } catch (Exception e) {
                throw new IllegalStateException("Failed to deserialize cached idempotent response", e);
            }
        }

        T result = action.get();
        try {
            String body = objectMapper.writeValueAsString(result);
            IdempotencyRecord record = IdempotencyRecord.builder()
                    .idempotencyKey(idempotencyKey)
                    .resourceType(resourceType)
                    .resourceId(extractId(result))
                    .responseBody(body)
                    .build();
            repository.save(record);
        } catch (Exception e) {
            throw new IllegalStateException("Failed to store idempotent response", e);
        }
        return result;
    }

    private String extractId(Object result) {
        try {
            var method = result.getClass().getMethod("getId");
            Object id = method.invoke(result);
            return id != null ? id.toString() : "unknown";
        } catch (Exception e) {
            return "unknown";
        }
    }
}
