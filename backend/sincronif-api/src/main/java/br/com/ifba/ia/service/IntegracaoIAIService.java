package br.com.ifba.ia.service;

import br.com.ifba.ia.dto.CalendarioPdfExtracaoResponseDto;
import br.com.ifba.ia.dto.GuiaRevisaoRequestDto;
import br.com.ifba.ia.dto.GuiaRevisaoResponseDto;
import br.com.ifba.ia.dto.MaterialManualUploadResponseDto;
import br.com.ifba.ia.dto.PlanoEstudosSemanalRequestDto;
import br.com.ifba.ia.dto.PlanoEstudosSemanalResponseDto;
import br.com.ifba.ia.dto.PrintSuapExtracaoResponseDto;

/**
 * Interface de contrato de serviço para os fluxos assistidos por Inteligência Artificial
 * do SincronIF: extração de calendário acadêmico em PDF (RF05), extração de grade horária
 * por print do SUAP (RF07), plano de estudos semanal na Camada 4 e guia de revisão via
 * RAG pgvector + ementa (padrão PRG04).
 *
 * @author Equipe SincronIF
 */
public interface IntegracaoIAIService {

    /**
     * Envia o PDF oficial do calendário acadêmico ao Supabase Storage e ao Gemini com JSON Schema,
     * retornando um DTO editável (período letivo, feriados, recessos, eventos e sábados letivos)
     * para revisão humana antes da publicação na Camada 1 (RF05).
     *
     * @param modalidadeId Identificador da modalidade de ensino alvo (ex.: SUPERIOR).
     * @param pdfBytes Conteúdo binário do arquivo PDF.
     * @param nomeOriginal Nome original do arquivo enviado (apenas para metadados/log).
     * @param usuarioAutenticadoId Identificador do usuário autenticado via JWT.
     * @return DTO editável pronto para revisão antes de persistência na Camada 1.
     */
    CalendarioPdfExtracaoResponseDto extrairCalendarioPdf(
            Long modalidadeId,
            byte[] pdfBytes,
            String nomeOriginal,
            Long usuarioAutenticadoId);

    /**
     * Extrai diários SUAP e códigos de horário (ex.: N12, N34, N56) de um print da grade do SUAP,
     * aplica as faixas reais de {@code FaixaHorarioCampus} e cria/mescla {@code Matricula} oficial
     * ou {@code PRINT_SUAP_LOCAL} mesclável (RF07).
     *
     * @param perfilEstudanteId Identificador opcional do perfil de estudante alvo (se nulo, usa o perfil do usuário autenticado).
     * @param imagemBytes Conteúdo binário da imagem (PNG, JPEG ou WebP).
     * @param nomeOriginal Nome original do arquivo enviado (apenas para log).
     * @param usuarioAutenticadoId Identificador do usuário autenticado via JWT.
     * @return Resumo dos diários extraídos, horários resolvidos e matrículas criadas/mescladas.
     */
    PrintSuapExtracaoResponseDto extrairPrintSuap(
            Long perfilEstudanteId,
            byte[] imagemBytes,
            String nomeOriginal,
            Long usuarioAutenticadoId);

    /**
     * Cruza provas, prazos acadêmicos/Classroom/TCC, aulas, dados de transporte intermunicipal
     * e janelas de estudo do usuário autenticado para gerar blocos de estudo editáveis na Camada 4.
     *
     * @param request Parâmetros opcionais de personalização da semana e persistência.
     * @param usuarioAutenticadoId Identificador do usuário autenticado via JWT.
     * @return Plano de estudos semanal com blocos editáveis na Camada 4.
     */
    PlanoEstudosSemanalResponseDto gerarPlanoEstudosSemanal(
            PlanoEstudosSemanalRequestDto request,
            Long usuarioAutenticadoId);

    /**
     * Executa RAG com consulta vetorial nativa pgvector ({@code <->}) combinada com a ementa
     * oficial da disciplina e histórico avaliativo da oferta para gerar resumo, estilo docente,
     * dicas de estudo e simulado estruturado em JSON.
     *
     * @param ofertaId Identificador da oferta de disciplina alvo.
     * @param request Parâmetros opcionais (tópico foco, quantidade de questões e limite RAG).
     * @param usuarioAutenticadoId Identificador do usuário autenticado via JWT.
     * @return Guia de revisão completo estruturado em JSON.
     */
    GuiaRevisaoResponseDto gerarGuiaRevisao(
            Long ofertaId,
            GuiaRevisaoRequestDto request,
            Long usuarioAutenticadoId);

    /**
     * Recebe um material manual de aula (.pdf, .txt ou .md de até 30 MB) enviado por usuário
     * autenticado, extrai texto UTF-8 para arquivos textuais ou envia PDFs diretamente à
     * Gemini Files API retornando a URI para uso em Resumo Ancorado e Simulado Interativo.
     *
     * @param arquivoBytes Conteúdo binário do arquivo enviado.
     * @param nomeOriginal Nome original do arquivo enviado.
     * @param contentType Tipo MIME reportado no multipart (opcional).
     * @param usuarioAutenticadoId Identificador do usuário autenticado via JWT.
     * @return Metadados do material processado ({@code TEXTO} ou {@code GEMINI_FILE}).
     */
    MaterialManualUploadResponseDto uploadMaterialManual(
            byte[] arquivoBytes,
            String nomeOriginal,
            String contentType,
            Long usuarioAutenticadoId);
}
