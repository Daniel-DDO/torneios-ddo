package com.ddo.torneios.service;

import com.ddo.torneios.dto.PreviaClassificadosDTO;
import com.ddo.torneios.model.*;
import com.ddo.torneios.repository.FaseTorneioRepository;
import com.ddo.torneios.repository.ParticipacaoFaseRepository;
import com.ddo.torneios.repository.PartidaRepository;
import com.ddo.torneios.service.gerador.GeradorMataMataFactory;
import com.ddo.torneios.service.gerador.GeradorPartidasStrategy;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
public class TransicaoFaseService {

    @Autowired
    private ParticipacaoFaseRepository participacaoRepository;

    @Autowired
    private PartidaRepository partidaRepository;

    @Autowired
    private GeradorMataMataFactory geradorFactory;

    @Autowired
    private FaseTorneioRepository faseRepository;

    @Transactional
    public void inicializarFaseMataMata(String novaFaseId) {
        FaseTorneio faseNova = faseRepository.findById(novaFaseId)
                .orElseThrow(() -> new IllegalArgumentException("Fase não encontrada com ID: " + novaFaseId));

        if (faseNova.getAlgoritmoMataMata() == null) {
            throw new IllegalStateException("A fase " + faseNova.getNome() + " não possui algoritmo configurado.");
        }

        if (faseNova.getOrdem() == 1) {
            gerarMataMataSemOrigem(faseNova);
        } else {
            transicionarDaFaseAnterior(faseNova);
        }
    }

    private void gerarMataMataSemOrigem(FaseTorneio fase) {
        List<ParticipacaoFase> participantesAtuais = participacaoRepository.findByFase(fase);

        if (participantesAtuais.isEmpty()) {
            throw new IllegalArgumentException("A fase é inicial/independente, mas não há times cadastrados nela. Adicione os times manualmente antes de gerar o mata-mata.");
        }

        int qtdEsperada = determinarQuantidadeClassificados(fase);

        if (participantesAtuais.size() != qtdEsperada) {
            throw new IllegalArgumentException(String.format("Quantidade incorreta de times para %s (%s). Esperado: %d, Encontrado: %d",
                    fase.getAlgoritmoMataMata(),
                    fase.getFaseInicialMataMata(),
                    qtdEsperada,
                    participantesAtuais.size()));
        }

        if (fase.getAlgoritmoMataMata() == AlgoritmoGeracaoMataMata.POTES_MANUAIS) {
            return;
        }

        gerarPartidasInterno(fase, participantesAtuais, fase.getAlgoritmoMataMata());
    }

    private void transicionarDaFaseAnterior(FaseTorneio faseNova) {
        List<ParticipacaoFase> novasParticipacoes = criarParticipacoesDaFaseAnterior(faseNova);

        if (faseNova.getAlgoritmoMataMata() != AlgoritmoGeracaoMataMata.POTES_MANUAIS) {
            gerarPartidasInterno(faseNova, novasParticipacoes, faseNova.getAlgoritmoMataMata());
        }
    }

    /**
     * Busca os classificados da fase anterior, cria e persiste as participações na fase nova.
     */
    private List<ParticipacaoFase> criarParticipacoesDaFaseAnterior(FaseTorneio faseNova) {
        int ordemAnterior = faseNova.getOrdem() - 1;
        FaseTorneio faseAnterior = faseRepository
                .findByTorneioIdAndOrdem(faseNova.getTorneio().getId(), ordemAnterior)
                .orElseThrow(() -> new IllegalArgumentException("Fase anterior (Ordem " + ordemAnterior + ") não encontrada."));

        int quantidadeClassificados = determinarQuantidadeClassificados(faseNova);
        Pageable limit = PageRequest.of(0, quantidadeClassificados);

        List<ParticipacaoFase> classificadosLiga = participacaoRepository
                .findByFaseIdOrderByPosicaoClassificacaoAsc(faseAnterior.getId(), limit);

        if (classificadosLiga.size() < quantidadeClassificados) {
            throw new IllegalArgumentException(
                    String.format("Fase anterior tem apenas %d participantes, mas a fase '%s' está configurada (%s) para exigir %d classificados.",
                            classificadosLiga.size(),
                            faseNova.getNome(),
                            faseNova.getFaseInicialMataMata(),
                            quantidadeClassificados)
            );
        }

        List<ParticipacaoFase> novasParticipacoes = criarParticipacoesParaNovaFase(classificadosLiga, faseNova, faseNova.getAlgoritmoMataMata());
        participacaoRepository.saveAll(novasParticipacoes);
        return novasParticipacoes;
    }

    @Transactional
    public void confirmarMataMataManual(String faseId) {
        FaseTorneio fase = faseRepository.findById(faseId)
                .orElseThrow(() -> new IllegalArgumentException("Fase não encontrada."));

        if (fase.getAlgoritmoMataMata() != AlgoritmoGeracaoMataMata.POTES_MANUAIS) {
            throw new IllegalArgumentException("Esta ação é exclusiva para fases configuradas como POTES_MANUAIS.");
        }

        List<ParticipacaoFase> participantesAtuais = participacaoRepository.findByFase(fase);

        if (participantesAtuais.isEmpty()) {
            throw new IllegalStateException("Nenhum participante encontrado nesta fase.");
        }

        gerarPartidasInterno(fase, participantesAtuais, AlgoritmoGeracaoMataMata.POTES_MANUAIS);
    }

    /**
     * Fluxo completo do POTES_MANUAIS a partir do popup de sorteio:
     * garante as participações da fase, grava o pote de cada time e gera as partidas.
     *
     * @param idsPoteA IDs de JogadorClube do Pote A
     * @param idsPoteB IDs de JogadorClube do Pote B
     */
    @Transactional
    public void definirPotesEGerar(String faseId, List<String> idsPoteA, List<String> idsPoteB) {
        if (idsPoteA == null || idsPoteB == null || idsPoteA.isEmpty() || idsPoteB.isEmpty()) {
            throw new IllegalArgumentException("Os dois potes precisam ter participantes.");
        }

        FaseTorneio fase = faseRepository.findById(faseId)
                .orElseThrow(() -> new IllegalArgumentException("Fase não encontrada."));

        if (fase.getAlgoritmoMataMata() != AlgoritmoGeracaoMataMata.POTES_MANUAIS) {
            throw new IllegalArgumentException("Esta ação é exclusiva para fases configuradas como POTES_MANUAIS.");
        }

        if (idsPoteA.size() != idsPoteB.size()) {
            throw new IllegalArgumentException(String.format(
                    "Os potes estão desbalanceados! Pote A: %d, Pote B: %d. Eles devem ter o mesmo tamanho.",
                    idsPoteA.size(), idsPoteB.size()));
        }

        Set<String> todosIds = new HashSet<>(idsPoteA);
        todosIds.addAll(idsPoteB);

        if (todosIds.size() != idsPoteA.size() + idsPoteB.size()) {
            throw new IllegalArgumentException("Há participantes repetidos entre os potes.");
        }

        int qtdEsperada = determinarQuantidadeClassificados(fase);
        if (todosIds.size() != qtdEsperada) {
            throw new IllegalArgumentException(String.format(
                    "Quantidade incorreta de times para %s (%s). Esperado: %d, Informado: %d",
                    fase.getAlgoritmoMataMata(),
                    fase.getFaseInicialMataMata(),
                    qtdEsperada,
                    todosIds.size()));
        }

        if (partidaRepository.countByFaseId(fase.getId()) > 0) {
            throw new IllegalStateException("Já existem partidas geradas para esta fase. Exclua as partidas antes de gerar novamente.");
        }

        List<ParticipacaoFase> participacoes = participacaoRepository.findByFase(fase);

        if (participacoes.isEmpty()) {
            if (fase.getOrdem() == 1) {
                throw new IllegalArgumentException("A fase é inicial/independente, mas não há times cadastrados nela. Adicione os times manualmente antes de gerar o mata-mata.");
            }
            participacoes = criarParticipacoesDaFaseAnterior(fase);
        }

        Map<String, ParticipacaoFase> porJogadorClube = participacoes.stream()
                .collect(Collectors.toMap(p -> p.getJogadorClube().getId(), Function.identity(), (a, b) -> a));

        if (!porJogadorClube.keySet().equals(todosIds)) {
            throw new IllegalArgumentException("Os participantes informados nos potes não correspondem aos participantes desta fase.");
        }

        for (String id : idsPoteA) {
            porJogadorClube.get(id).setGrupo("Pote A");
        }
        for (String id : idsPoteB) {
            porJogadorClube.get(id).setGrupo("Pote B");
        }

        participacaoRepository.saveAll(participacoes);

        gerarPartidasInterno(fase, participacoes, AlgoritmoGeracaoMataMata.POTES_MANUAIS);
    }

    private void gerarPartidasInterno(FaseTorneio fase, List<ParticipacaoFase> participantes, AlgoritmoGeracaoMataMata algoritmo) {
        if (partidaRepository.countByFaseId(fase.getId()) > 0) {
            throw new IllegalStateException("Já existem partidas geradas para esta fase. Exclua as partidas antes de gerar novamente.");
        }

        GeradorPartidasStrategy<Partida> estrategia = geradorFactory.obterEstrategia(algoritmo);
        List<Partida> partidasGeradas = estrategia.gerar(fase, participantes);

        if (!partidasGeradas.isEmpty()) {
            partidaRepository.saveAll(partidasGeradas);
        }
    }

    private List<ParticipacaoFase> criarParticipacoesParaNovaFase(List<ParticipacaoFase> origem,
                                                                  FaseTorneio destino,
                                                                  AlgoritmoGeracaoMataMata algoritmo) {
        List<ParticipacaoFase> listaNova = new ArrayList<>();
        int totalClassificados = origem.size();

        for (int i = 0; i < totalClassificados; i++) {
            ParticipacaoFase pAntiga = origem.get(i);
            ParticipacaoFase pNova = new ParticipacaoFase();

            pNova.setFase(destino);
            pNova.setJogadorClube(pAntiga.getJogadorClube());
            pNova.setPosicaoClassificacao(i + 1);

            pNova.setPontos(0);
            pNova.setVitorias(0);
            pNova.setEmpates(0);
            pNova.setDerrotas(0);
            pNova.setGolsPro(0);
            pNova.setGolsContra(0);
            pNova.setSaldoGols(0);
            pNova.setPartidasJogadas(0);

            if (pAntiga.getEquipe() == null) {
                log.warn("Classificado sem equipe na fase anterior: {} ({}) - posição {}",
                        pAntiga.getJogadorClube().getJogador().getNome(),
                        pAntiga.getJogadorClube().getClube().getNome(),
                        i + 1);
            }

            pNova.setEquipe(pAntiga.getEquipe());

            if (algoritmo == AlgoritmoGeracaoMataMata.POTES_MANUAIS ||
                    algoritmo == AlgoritmoGeracaoMataMata.SORTEIO_DIRIGIDO) {
                if (i < totalClassificados / 2) {
                    pNova.setGrupo("Pote A");
                } else {
                    pNova.setGrupo("Pote B");
                }
            } else {
                pNova.setGrupo(null);
            }

            listaNova.add(pNova);
        }
        return listaNova;
    }

    private int determinarQuantidadeClassificados(FaseTorneio fase) {
        FaseMataMata etapa = fase.getFaseInicialMataMata();

        if (etapa != null) {
            if (fase.getAlgoritmoMataMata() == AlgoritmoGeracaoMataMata.COPA_LIGA
                    && etapa == FaseMataMata.OITAVAS) {
                return 8;
            }
            return etapa.getNumeroTimes();
        }
        return 16;
    }

    public PreviaClassificadosDTO obterPreviaClassificados(String novaFaseId) {
        FaseTorneio faseNova = faseRepository.findById(novaFaseId)
                .orElseThrow(() -> new IllegalArgumentException("Fase não encontrada."));

        boolean ehFaseInicial = (faseNova.getOrdem() == 1);

        if (ehFaseInicial) {
            List<ParticipacaoFase> atuais = participacaoRepository.findByFase(faseNova);
            List<PreviaClassificadosDTO.ResumoClassificado> lista = atuais.stream()
                    .map(p -> new PreviaClassificadosDTO.ResumoClassificado(
                            p.getPosicaoClassificacao(),
                            p.getJogadorClube().getId(),
                            p.getJogadorClube().getJogador().getNome(),
                            p.getJogadorClube().getClube().getNome(),
                            p.getJogadorClube().getClube().getImagem()
                    )).toList();
            return new PreviaClassificadosDTO("ID atual","Fase Atual (Manual)", lista.size(), lista);
        }

        int ordemAnterior = faseNova.getOrdem() - 1;
        FaseTorneio faseAnterior = faseRepository
                .findByTorneioIdAndOrdem(faseNova.getTorneio().getId(), ordemAnterior)
                .orElseThrow(() -> new IllegalArgumentException("Fase anterior não encontrada."));

        int qtd = determinarQuantidadeClassificados(faseNova);
        Pageable limit = PageRequest.of(0, qtd);

        List<ParticipacaoFase> classificados = participacaoRepository
                .findByFaseIdOrderByPosicaoClassificacaoAsc(faseAnterior.getId(), limit);

        List<PreviaClassificadosDTO.ResumoClassificado> listaResumo = new ArrayList<>();

        for (int i = 0; i < classificados.size(); i++) {
            ParticipacaoFase p = classificados.get(i);
            listaResumo.add(new PreviaClassificadosDTO.ResumoClassificado(
                    i + 1,
                    p.getJogadorClube().getId(),
                    p.getJogadorClube().getJogador().getNome(),
                    p.getJogadorClube().getClube().getNome(),
                    p.getJogadorClube().getClube().getImagem()
            ));
        }

        return new PreviaClassificadosDTO(faseAnterior.getId(), faseAnterior.getNome(), qtd, listaResumo);
    }

    @Transactional
    public void distribuirEliminadosCopaLiga(String idFaseCopaLiga, List<ParticipacaoFase> eliminadosLigaReal) {

        if (eliminadosLigaReal.size() != 4) {
            throw new IllegalArgumentException("É necessário fornecer exatamente 4 eliminados da Liga Real para preencher as Quartas.");
        }

        FaseTorneio faseCopa = faseRepository.findById(idFaseCopaLiga)
                .orElseThrow(() -> new IllegalArgumentException("Fase da Copa Liga não encontrada."));

        List<ParticipacaoFase> novosParticipantes = new ArrayList<>();

        for (ParticipacaoFase antigo : eliminadosLigaReal) {
            boolean jaExiste = participacaoRepository.existsByFaseIdAndJogadorClubeId(
                    faseCopa.getId(), antigo.getJogadorClube().getId());

            if (jaExiste) {
                novosParticipantes.add(participacaoRepository.findByFaseIdAndJogadorClubeId(
                        faseCopa.getId(), antigo.getJogadorClube().getId()).orElseThrow());
            } else {
                ParticipacaoFase novo = new ParticipacaoFase();
                novo.setFase(faseCopa);
                novo.setJogadorClube(antigo.getJogadorClube());
                novo.setPontos(0);
                novo.setVitorias(0);
                novo.setEmpates(0);
                novo.setDerrotas(0);
                novo.setGolsPro(0);
                novo.setGolsContra(0);
                novo.setSaldoGols(0);
                novo.setPartidasJogadas(0);
                novo.setGrupo("Entrada Quartas");

                novosParticipantes.add(participacaoRepository.save(novo));
            }
        }

        List<Partida> partidasQuartas = partidaRepository.findByFaseId(idFaseCopaLiga).stream()
                .filter(p -> p.getEtapaMataMata() == FaseMataMata.QUARTAS)
                .collect(Collectors.toList());

        if (partidasQuartas.isEmpty()) {
            throw new IllegalStateException("Não foram encontradas partidas de Quartas de Final nesta fase da Copa Liga.");
        }

        Collections.shuffle(novosParticipantes);

        for (int i = 0; i < 4; i++) {
            int chaveIndex = i + 1;

            ParticipacaoFase participanteSorteado = novosParticipantes.get(i);

            JogadorClube jogadorSorteado = participanteSorteado.getJogadorClube();

            List<Partida> jogosDaChave = partidasQuartas.stream()
                    .filter(p -> p.getChaveIndex() != null && p.getChaveIndex() == chaveIndex)
                    .collect(Collectors.toList());

            for (Partida jogo : jogosDaChave) {
                if (jogo.getTipoPartida() == TipoPartida.MATA_MATA_IDA) {
                    jogo.setMandante(jogadorSorteado);
                }
                else if (jogo.getTipoPartida() == TipoPartida.MATA_MATA_VOLTA) {
                    jogo.setVisitante(jogadorSorteado);
                }
                else if (jogo.getTipoPartida() == TipoPartida.MATA_MATA_UNICO) {
                    jogo.setMandante(jogadorSorteado);
                }
            }
        }

        partidaRepository.saveAll(partidasQuartas);
    }
}