package com.ddo.torneios.service;

import com.ddo.torneios.dto.*;
import com.ddo.torneios.repository.*;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class FinalizarLigaEquipeService {

    private final FaseTorneioRepository faseRepo;
    private final PartidaRepository partidaRepo;
    private final ParticipacaoFaseRepository participacaoRepo;
    private final ClassificacaoEquipeService classificacaoEquipeService;
    private final TituloService tituloService;

    @Transactional
    public FinalizarLigaResultadoDTO finalizar(String faseId, String tituloId, String nomeEdicao) {
        if (!faseRepo.existsById(faseId))
            throw new EntityNotFoundException("Fase não encontrada.");
        if (!partidaRepo.existsByFaseId(faseId))
            throw new IllegalStateException("A fase não tem partidas geradas.");

        // Pode finalizar se TODAS as partidas estiverem realizadas OU anuladas.
        // Pendente = nem realizada, nem anulada.
        long pendentes = partidaRepo.countByFaseIdAndRealizadaFalseAndAnuladaFalse(faseId);
        if (pendentes > 0) {
            throw new IllegalStateException(
                    pendentes == 1
                            ? "Ainda há 1 partida pendente nesta fase (nem realizada, nem anulada)."
                            : "Ainda há " + pendentes + " partidas pendentes nesta fase (nem realizadas, nem anuladas).");
        }

        List<ClassificacaoEquipeDTO> tabela =
                classificacaoEquipeService.classificar(faseRepo.getReferenceById(faseId));
        if (tabela.isEmpty())
            throw new IllegalStateException("Não há equipes classificadas nesta fase.");

        ClassificacaoEquipeDTO campea = tabela.get(0);

        List<MembroEquipeDTO> membros = participacaoRepo.membrosDaEquipe(faseId, campea.equipeId());
        if (membros.isEmpty())
            throw new IllegalStateException("A equipe campeã não tem membros.");

        List<String> jogadorClubeIds = membros.stream()
                .map(m -> participacaoRepo.buscarParticipacaoComEquipe(m.participacaoId())
                        .orElseThrow(() -> new EntityNotFoundException("Participação não encontrada: " + m.participacaoId()))
                        .jogadorClubeId())
                .toList();

        // Se algum já tiver o título dessa edição, o TituloService lança exceção e a
        // transação inteira volta atrás: ninguém recebe pela metade.
        for (String jogadorClubeId : jogadorClubeIds) {
            tituloService.concederTituloAoJogador(jogadorClubeId, tituloId, nomeEdicao);
        }

        return new FinalizarLigaResultadoDTO(campea.equipeId(), campea.nome(), jogadorClubeIds.size());
    }
}