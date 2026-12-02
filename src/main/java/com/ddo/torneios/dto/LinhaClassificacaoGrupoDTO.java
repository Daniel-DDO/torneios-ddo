package com.ddo.torneios.dto;

/**
 * Linha da classificação DENTRO de um grupo.
 * posicaoGeral só é preenchida no ranking geral (melhores 1ºs, melhores 2ºs...), útil para o mata-mata.
 */
public record LinhaClassificacaoGrupoDTO(
        String participacaoId,
        String jogadorClubeId,
        String grupo,
        int posicaoGrupo,
        Integer posicaoGeral,
        String nomeJogador,
        String nomeClube,
        String imagemClube,
        int pontos,
        int jogos,
        int vitorias,
        int empates,
        int derrotas,
        int golsPro,
        int golsContra,
        int saldoGols,
        double aproveitamento,
        String zonaNome,
        String zonaCor
) {
    public LinhaClassificacaoGrupoDTO comPosicaoGeral(int posicao) {
        return new LinhaClassificacaoGrupoDTO(
                participacaoId, jogadorClubeId, grupo, posicaoGrupo, posicao,
                nomeJogador, nomeClube, imagemClube,
                pontos, jogos, vitorias, empates, derrotas,
                golsPro, golsContra, saldoGols, aproveitamento,
                zonaNome, zonaCor);
    }

    public double saldoPorJogo() {
        return jogos > 0 ? (double) saldoGols / jogos : 0.0;
    }

    public double golsProPorJogo() {
        return jogos > 0 ? (double) golsPro / jogos : 0.0;
    }
}
