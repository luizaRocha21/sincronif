package br.com.ifba.ia.controller;

import br.com.ifba.ia.dto.CalendarioPdfExtracaoResponseDto;
import br.com.ifba.ia.dto.GuiaRevisaoRequestDto;
import br.com.ifba.ia.dto.GuiaRevisaoResponseDto;
import br.com.ifba.ia.dto.MaterialManualUploadResponseDto;
import br.com.ifba.ia.dto.PlanoEstudosSemanalRequestDto;
import br.com.ifba.ia.dto.PlanoEstudosSemanalResponseDto;
import br.com.ifba.ia.dto.PrintSuapExtracaoResponseDto;
import br.com.ifba.ia.service.IntegracaoIAIService;
import br.com.ifba.infrastructure.exception.BusinessException;
import br.com.ifba.infrastructure.security.JwtService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/**
 * Controlador REST para fluxos assistidos por Inteligência Artificial do SincronIF:
 * extração revisável de calendário acadêmico em PDF (RF05), extração de grade horária
 * por captura de tela do SUAP (RF07), geração de plano de estudos semanal na Camada 4
 * e guia de revisão via RAG pgvector + ementa (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
@RestController
@RequestMapping(path = "/ia")
@RequiredArgsConstructor
public class IntegracaoIAController {

    private static final long MAX_PDF_BYTES = 15L * 1024L * 1024L;
    private static final long MAX_IMAGEM_BYTES = 10L * 1024L * 1024L;
    private static final long MAX_MATERIAL_MANUAL_BYTES = 30L * 1024L * 1024L;

    private final IntegracaoIAIService integracaoIAService;
    private final JwtService jwtService;

    /**
     * Recebe um PDF oficial de calendário acadêmico, envia o arquivo ao Supabase Storage e ao
     * Gemini com JSON Schema, retornando um DTO editável (período letivo, feriados, recessos,
     * eventos e sábados letivos) para revisão humana antes de publicar na Camada 1 (RF05).
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (RF05 - restrito a SUPER_ADMIN e ADMIN_CURSO via JWT)
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param arquivo Arquivo PDF do calendário acadêmico (máximo 15 MB).
     * @param modalidadeId Identificador da modalidade de ensino alvo.
     * @return ResponseEntity contendo CalendarioPdfExtracaoResponseDto editável (200 OK).
     */
    @PostMapping(
            path = "/extrair-calendario-pdf",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<CalendarioPdfExtracaoResponseDto> extrairCalendarioPdf(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @RequestParam("arquivo") MultipartFile arquivo,
            @RequestParam("modalidadeId") Long modalidadeId) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        if (arquivo == null || arquivo.isEmpty()) {
            throw new BusinessException("O arquivo PDF do calendário acadêmico é obrigatório.");
        }
        if (arquivo.getSize() > MAX_PDF_BYTES) {
            throw new BusinessException("O arquivo PDF excede o limite máximo permitido de 15 MB.");
        }

        try {
            CalendarioPdfExtracaoResponseDto response = integracaoIAService.extrairCalendarioPdf(
                    modalidadeId,
                    arquivo.getBytes(),
                    arquivo.getOriginalFilename(),
                    usuarioAutenticadoId
            );
            return ResponseEntity.status(HttpStatus.OK).body(response);
        } catch (IOException ex) {
            throw new BusinessException("Não foi possível ler o arquivo PDF enviado.");
        }
    }

    /**
     * Recebe um print da grade de horários do SUAP (PNG, JPEG ou WebP), extrai diários e códigos
     * de horário (N12, N34, N56 etc.), aplica os horários reais de {@code FaixaHorarioCampus} e
     * cria/mescla {@code Matricula} oficial ou {@code PRINT_SUAP_LOCAL} mesclável (RF07).
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (RF07 - valida propriedade do perfil estudantil ou escopo administrativo via JWT)
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param arquivo Captura de tela do SUAP em formato PNG, JPEG ou WebP (máximo 10 MB).
     * @param perfilEstudanteId Identificador opcional do perfil de estudante (padrão: próprio estudante autenticado).
     * @return ResponseEntity contendo PrintSuapExtracaoResponseDto (201 Created).
     */
    @PostMapping(
            path = "/extrair-print-suap",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<PrintSuapExtracaoResponseDto> extrairPrintSuap(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @RequestParam(name = "arquivo", required = false) MultipartFile arquivo,
            @RequestParam(name = "file", required = false) MultipartFile file,
            @RequestParam(name = "imagem", required = false) MultipartFile imagem,
            @RequestParam(name = "perfilEstudanteId", required = false) Long perfilEstudanteId) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        MultipartFile arquivoEfetivo = (arquivo != null && !arquivo.isEmpty())
                ? arquivo
                : ((file != null && !file.isEmpty()) ? file : imagem);
        if (arquivoEfetivo == null || arquivoEfetivo.isEmpty()) {
            throw new BusinessException("A imagem do print do SUAP é obrigatória.");
        }
        if (arquivoEfetivo.getSize() > MAX_IMAGEM_BYTES) {
            throw new BusinessException("A imagem enviada excede o limite máximo permitido de 10 MB.");
        }

        try {
            PrintSuapExtracaoResponseDto response = integracaoIAService.extrairPrintSuap(
                    perfilEstudanteId,
                    arquivoEfetivo.getBytes(),
                    arquivoEfetivo.getOriginalFilename(),
                    usuarioAutenticadoId
            );
            return ResponseEntity.status(HttpStatus.CREATED).body(response);
        } catch (IOException ex) {
            throw new BusinessException("Não foi possível ler a imagem do print do SUAP enviada.");
        }
    }

    /**
     * Cruza provas, prazos (acadêmicos, Classroom e marcos de TCC), aulas, rotina de transporte
     * e janelas de estudo do usuário autenticado, gerando blocos editáveis na Camada 4.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (isolado por usuário via JWT; blocos salvos na Camada 4 são editáveis)
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param request Parâmetros opcionais de personalização do plano semanal.
     * @return ResponseEntity contendo PlanoEstudosSemanalResponseDto (201 Created).
     */
    @PostMapping(
            path = "/plano-estudos-semanal",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<PlanoEstudosSemanalResponseDto> gerarPlanoEstudosSemanal(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @RequestBody(required = false) @Valid PlanoEstudosSemanalRequestDto request) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        PlanoEstudosSemanalResponseDto response = integracaoIAService.gerarPlanoEstudosSemanal(
                request, usuarioAutenticadoId);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * Executa RAG com busca vetorial nativa pgvector ({@code <->}) sobre os materiais do Classroom
     * da oferta combinados à ementa oficial da disciplina e histórico de avaliações, gerando resumo,
     * estilo docente, dicas de estudo e simulado estruturado em JSON.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.0 (valida escopo de acesso ao curso da oferta via JWT)
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param ofertaId Identificador da oferta de disciplina.
     * @param request Parâmetros opcionais (tópico foco, quantidade de questões e limite RAG).
     * @return ResponseEntity contendo GuiaRevisaoResponseDto estruturado em JSON (200 OK).
     */
    @PostMapping(
            path = "/guia-revisao/{ofertaId}",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<GuiaRevisaoResponseDto> gerarGuiaRevisao(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @PathVariable("ofertaId") Long ofertaId,
            @RequestBody(required = false) @Valid GuiaRevisaoRequestDto request) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        GuiaRevisaoResponseDto response = integracaoIAService.gerarGuiaRevisao(
                ofertaId, request, usuarioAutenticadoId);
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }

    /**
     * Recebe um material manual da aula (.pdf, .txt ou .md de até 30 MB) via multipart/form-data
     * para uso em Resumo Ancorado e Simulado Interativo. Arquivos .txt/.md retornam texto extraído
     * em UTF-8 e arquivos .pdf são enviados diretamente à Gemini Files API retornando {@code fileUri}.
     *
     * @author Equipe SincronIF
     * @apiNote Criado na versão 1.1 (liberado para ESTUDANTE, MEMBRO_DA, DOCENTE, COORDENACAO/ADMIN via JWT)
     * @param authorizationHeader Cabeçalho HTTP Authorization no padrão Bearer.
     * @param arquivo Arquivo manual da aula (.pdf, .txt ou .md, máximo 30 MB).
     * @return ResponseEntity contendo MaterialManualUploadResponseDto (200 OK).
     */
    @PostMapping(
            path = "/materiais-manuais/upload",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    public ResponseEntity<MaterialManualUploadResponseDto> uploadMaterialManual(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorizationHeader,
            @RequestParam("arquivo") MultipartFile arquivo) {
        Long usuarioAutenticadoId = extrairUsuarioAutenticadoId(authorizationHeader);
        if (arquivo == null || arquivo.isEmpty()) {
            throw new BusinessException("O arquivo do material manual é obrigatório.");
        }
        if (arquivo.getSize() > MAX_MATERIAL_MANUAL_BYTES) {
            throw new BusinessException("O arquivo enviado excede o limite máximo permitido de 30 MB.");
        }

        try {
            MaterialManualUploadResponseDto response = integracaoIAService.uploadMaterialManual(
                    arquivo.getBytes(),
                    arquivo.getOriginalFilename(),
                    arquivo.getContentType(),
                    usuarioAutenticadoId
            );
            return ResponseEntity.status(HttpStatus.OK).body(response);
        } catch (IOException ex) {
            throw new BusinessException("Não foi possível ler o arquivo enviado.");
        }
    }

    private Long extrairUsuarioAutenticadoId(String authorizationHeader) {
        String token = jwtService.extrairTokenBearer(authorizationHeader);
        return jwtService.validarToken(token).usuarioId();
    }
}
