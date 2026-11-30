package com.example.servicehub_api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;
import com.fasterxml.jackson.annotation.JsonAlias;

@Data
public class AvaliacaoRequestDTO {
    @JsonAlias("rating") @NotNull @Min(1) @Max(5)
    private Integer nota;
    @JsonAlias("comment") @Size(max = 2000)
    private String comentario;
    @JsonAlias("requestId") @NotNull @Positive
    private Long contratoId;
}
