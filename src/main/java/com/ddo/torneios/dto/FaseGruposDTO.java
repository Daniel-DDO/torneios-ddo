package com.ddo.torneios.dto;

import java.util.List;

/**
 * Visão completa da fase de grupos para a tela: classificação e partidas de cada grupo.
 */
public record FaseGruposDTO(
        String faseId,
        boolean temJogoVolta,
        boolean gruposConfigurados,
        boolean partidasGeradas,
        List<GrupoDTO> grupos
) {
    public record GrupoDTO(
            String nome,
            List<LinhaClassificacaoGrupoDTO> classificacao,
            List<PartidaGrupoDTO> partidas
    ) {
    }

    public record PartidaGrupoDTO(
            String id,
            int rodada,
            String mandanteId,
            String mandanteNome,
            String mandanteClube,
            String visitanteId,
            String visitanteNome,
            String visitanteClube,
            Integer golsMandante,
            Integer golsVisitante,
            boolean realizada,
            boolean wo,
            boolean anulada
    ) {
    }
}
