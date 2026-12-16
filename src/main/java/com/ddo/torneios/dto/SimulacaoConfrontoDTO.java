package com.ddo.torneios.dto;

import java.util.List;

public record SimulacaoConfrontoDTO(
        JogadorSimulacaoDTO jogador1,
        JogadorSimulacaoDTO jogador2,
        CenarioDTO cenarioIdeal,
        CenarioDTO cenarioHabitual,   // null quando coincide com o cenário ideal
        String confianca              // "Alta" | "Média" | "Baixa"
) {

    public record DesempenhoClubeDTO(
            String clubeId,
            String clubeNome,
            String clubeSigla,
            String clubeImagem,
            int jogos,
            int vitorias,
            int empates,
            int derrotas,
            int golsPro,
            int golsContra,
            double aproveitamento,    // % de pontos, 0-100
            double nota               // índice interno de ranking (suavizado)
    ) {}

    public record JogadorSimulacaoDTO(
            String jogadorId,
            String nome,
            List<DesempenhoClubeDTO> melhoresClubes,   // top 3
            DesempenhoClubeDTO clubeMaisUsado
    ) {}

    public record PlacarProvavelDTO(
            int golsJ1,
            int golsJ2,
            double probabilidade       // % 0-100
    ) {}

    public record CenarioDTO(
            DesempenhoClubeDTO clubeJ1,
            DesempenhoClubeDTO clubeJ2,
            double golsEsperadosJ1,
            double golsEsperadosJ2,
            double probVitoriaJ1,
            double probEmpate,
            double probVitoriaJ2,
            String favoritoId,          // null = equilibrado
            double margemFavoritismo,   // pp entre as duas probabilidades de vitória
            PlacarProvavelDTO placarMaisProvavel,
            List<PlacarProvavelDTO> placaresAlternativos,
            double probAmbosMarcam,
            double probMaisDe25Gols
    ) {}
}