package com.ddo.torneios.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record ResultadoPartidaGrupoRequestDTO(
        @NotNull @Min(0) Integer golsMandante,
        @NotNull @Min(0) Integer golsVisitante,
        boolean wo,
        @Min(0) Integer cartoesAmarelosMandante,
        @Min(0) Integer cartoesVermelhosMandante,
        @Min(0) Integer cartoesAmarelosVisitante,
        @Min(0) Integer cartoesVermelhosVisitante
) {
}
