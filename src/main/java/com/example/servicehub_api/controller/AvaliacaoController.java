package com.example.servicehub_api.controller;

import com.example.servicehub_api.dto.AvaliacaoRequestDTO;
import com.example.servicehub_api.dto.AvaliacaoResponseDTO;
import com.example.servicehub_api.dto.ServiceRequestReviewDTO;
import com.example.servicehub_api.service.AvaliacaoService;
import com.example.servicehub_api.util.Pagination;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
public class AvaliacaoController {

    private final AvaliacaoService avaliacaoService;

    public AvaliacaoController(AvaliacaoService avaliacaoService) {
        this.avaliacaoService = avaliacaoService;
    }

    @PostMapping({"/api/v1/avaliacoes", "/api/avaliacoes"})
    @ResponseStatus(HttpStatus.CREATED)
    @io.swagger.v3.oas.annotations.security.SecurityRequirement(name = "bearerAuth")
    @PreAuthorize("hasAnyRole('CLIENT', 'ADMIN')")
    public AvaliacaoResponseDTO criar(@Valid @RequestBody AvaliacaoRequestDTO dto) {
        return avaliacaoService.salvar(dto);
    }

    @PostMapping("/api/v1/service-requests/{requestId}/reviews")
    @ResponseStatus(HttpStatus.CREATED)
    @io.swagger.v3.oas.annotations.security.SecurityRequirement(name = "bearerAuth")
    @PreAuthorize("hasRole('CLIENT')")
    public AvaliacaoResponseDTO reviewServiceRequest(@PathVariable Long requestId,
                                                      @Valid @RequestBody ServiceRequestReviewDTO dto) {
        return avaliacaoService.salvar(requestId, dto);
    }

    @GetMapping({"/api/v1/prestadores/{prestadorId}/avaliacoes", "/api/prestadores/{prestadorId}/avaliacoes"})
    public Page<AvaliacaoResponseDTO> listarPorPrestador(@PathVariable Long prestadorId,
                                                          @RequestParam(defaultValue = "0") int page,
                                                          @RequestParam(defaultValue = "20") int size) {
        return avaliacaoService.buscarPorPrestador(prestadorId, Pagination.of(page, size));
    }

    @GetMapping("/api/v1/services/{serviceId}/reviews")
    public Page<AvaliacaoResponseDTO> reviewsForService(@PathVariable Long serviceId,
                                                        @RequestParam(defaultValue = "0") int page,
                                                        @RequestParam(defaultValue = "20") int size) {
        return avaliacaoService.buscarPorServico(serviceId, Pagination.of(page, size));
    }
}
