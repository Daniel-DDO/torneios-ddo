package com.ddo.torneios.dto;

import jakarta.validation.constraints.NotNull;

import java.util.Map;

/**
 * Configuração dos grupos de uma fase.
 *
 * SORTEIO: o back sorteia. quantidadeGrupos é opcional (se nulo, usa ceil(n / 4)).
 * MANUAL:  o front envia atribuicoes = { participacaoFaseId -> letra do grupo }.
 */
public record ConfigurarGruposRequestDTO(
        @NotNull Modo modo,
        Integer quantidadeGrupos,
        Map<String, String> atribuicoes
) {
    public enum Modo { SORTEIO, MANUAL }
}
