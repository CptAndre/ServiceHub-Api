package com.example.servicehub_api.dto;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ServiceRequestCreateDTO {
    @NotNull
    @Positive
    private Long serviceId;

    @Future
    private LocalDateTime scheduledAt;

    @Size(max = 2000)
    private String notes;
}
