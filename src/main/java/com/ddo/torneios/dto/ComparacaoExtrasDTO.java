package com.ddo.torneios.dto;

import java.util.List;

public record ComparacaoExtrasDTO(
        int totalAdversariosComuns,
        List<AdversarioComumDTO> adversariosComuns,
        DesempenhoMataMataDTO mataMataJogador1,
        DesempenhoMataMataDTO mataMataJogador2,
        ClubesComparacaoDTO clubes,
        DisponibilidadeComumDTO disponibilidade) {}