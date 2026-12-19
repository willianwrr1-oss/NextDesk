package com.nextdesk.app.domain.templates

import com.nextdesk.app.domain.templates.PageBuilder.Companion.BLUE
import com.nextdesk.app.domain.templates.PageBuilder.Companion.GRAY
import com.nextdesk.app.domain.templates.PageBuilder.Companion.MIST
import com.nextdesk.app.domain.templates.PageBuilder.Companion.NAVY

class TemplateDef(
    val key: String,
    val name: String,
    val group: TemplateGroup,
    val description: String,
    val build: () -> TemplatePage,
)

/** Templates que acompanham o app. Cada um é montado em código com os elementos do editor, então tudo é editável. */
object BuiltInTemplates {

    val all: List<TemplateDef> = listOf(
        TemplateDef("blank", "Página em branco", TemplateGroup.BASICAS, "Folha limpa em A4.") {
            PageBuilder("A4", false).build()
        },
        TemplateDef("ruled", "Página pautada", TemplateGroup.BASICAS, "Linhas para escrita à mão.") {
            PageBuilder("A4", false, "RULED").build()
        },
        TemplateDef("grid", "Página quadriculada", TemplateGroup.BASICAS, "Quadriculado para esquemas e cálculos.") {
            PageBuilder("A4", false, "GRID").build()
        },
        TemplateDef("dotted", "Página pontilhada", TemplateGroup.BASICAS, "Pontos para desenho livre.") {
            PageBuilder("A4", false, "DOTTED").build()
        },
        TemplateDef("meeting", "Ata de reunião", TemplateGroup.BASICAS, "Participantes, pauta, decisões e ações.") { meeting() },
        TemplateDef("todo", "Lista de tarefas", TemplateGroup.BASICAS, "Vinte caixas de seleção para escrever ao lado.") { todo() },

        TemplateDef("sipoc", "SIPOC", TemplateGroup.QUALIDADE, "Fornecedores, entradas, processo, saídas e clientes.") { sipoc() },
        TemplateDef("turtle", "Diagrama de tartaruga", TemplateGroup.QUALIDADE, "Entradas, saídas, recursos, métodos, pessoas e indicadores.") { turtle() },
        TemplateDef("fmea", "FMEA de processo (AIAG & VDA)", TemplateGroup.QUALIDADE, "Modos de falha, efeitos, causas, controles e prioridade de ação (AP).") { fmea() },
        TemplateDef("control_plan", "Plano de controle", TemplateGroup.QUALIDADE, "Características, especificação, método, amostragem e plano de reação.") { controlPlan() },
        TemplateDef("a3", "Relatório A3", TemplateGroup.QUALIDADE, "Contexto, situação atual, meta, causa raiz, contramedidas e acompanhamento.") { a3() },
        TemplateDef("apqp", "APQP", TemplateGroup.QUALIDADE, "Cinco fases com entregas, responsáveis, prazos e status.") { apqp() },
        TemplateDef("ppap", "Controle de PPAP", TemplateGroup.QUALIDADE, "Os 18 elementos, nível de submissão e aprovação do PSW.") { ppap() },

        TemplateDef("audit_process", "Auditoria de processo", TemplateGroup.QUALIDADE, "Requisito, avaliação, evidência, resultado e ações.") { auditProcess() },
        TemplateDef("audit_product", "Auditoria de produto", TemplateGroup.QUALIDADE, "Características, critérios, resultados por amostra e disposição.") { auditProduct() },
        TemplateDef("d8", "Relatório 8D", TemplateGroup.QUALIDADE, "As oito disciplinas: equipe, problema, contenção, causa, ações e prevenção.") { d8() },
        TemplateDef("five_whys", "5 Porquês", TemplateGroup.QUALIDADE, "Cadeia de cinco porquês até a causa raiz, com plano de ação.") { fiveWhys() },
        TemplateDef("ishikawa", "Diagrama de Ishikawa", TemplateGroup.QUALIDADE, "Espinha de peixe com os 6M: máquina, método, material, mão de obra, medição e meio ambiente.") { ishikawa() },
        TemplateDef("rnc", "Relatório de não conformidade (RNC)", TemplateGroup.QUALIDADE, "Descrição, evidências, contenção, disposição, causa e ações.") { rnc() },

        TemplateDef("work_instruction", "Instrução de trabalho", TemplateGroup.INDUSTRIAL, "Figura da operação, EPIs, passos, pontos-chave e segurança.") { workInstruction() },
        TemplateDef("process_sheet", "Ficha de processo", TemplateGroup.INDUSTRIAL, "Objetivo, entradas, saídas, recursos, parâmetros e indicadores.") { processSheet() },

        TemplateDef("oee", "Indicadores OEE", TemplateGroup.INDUSTRIAL, "Disponibilidade, performance, qualidade e histórico por máquina.") { oee() },
        TemplateDef("pcp", "Planejamento e controle da produção (PCP)", TemplateGroup.INDUSTRIAL, "Ordens de produção, atendimento ao plano, capacidade e backlog.") { pcp() },

        TemplateDef("kpi_dashboard", "Dashboard de indicadores", TemplateGroup.ESTRATEGICA, "Cartões de meta, histórico mensal e áreas para gráficos.") { kpiDashboard() },
        TemplateDef("risk_matrix", "Matriz de riscos", TemplateGroup.ESTRATEGICA, "Matriz 5x5 de probabilidade por impacto e lista de riscos.") { riskMatrix() },

        TemplateDef("gantt", "Cronograma (Gantt)", TemplateGroup.PROJETOS, "Atividades, responsáveis, datas e 12 semanas.") { gantt() },
        TemplateDef("5w2h", "Plano de ação 5W2H", TemplateGroup.PROJETOS, "O quê, por quê, onde, quando, quem, como e quanto.") { fiveW2H() },
    )

    fun byKey(key: String): TemplateDef? = all.firstOrNull { it.key == key }

    // ---------------------------------------------------------------- básicas

    private fun meeting(): TemplatePage = PageBuilder("A4", false).apply {
        title("Ata de reunião")
        infoBar(60f, listOf("Data", "Hora", "Local", "Facilitador"), listOf(1f, 0.7f, 1.2f, 1.4f))
        card(margin, 116f, contentWidth, 70f, "Participantes")
        card(margin, 196f, contentWidth, 110f, "Pauta")
        card(margin, 316f, contentWidth, 180f, "Discussões e decisões")
        table(
            margin, 508f, listOf(3f, 1.2f, 0.8f),
            listOf(listOf("Ação", "Responsável", "Prazo")) + List(8) { listOf("", "", "") },
            rowH = 26f, headerH = 22f,
        )
    }.build()

    private fun todo(): TemplatePage = PageBuilder("A4", false).apply {
        title("Lista de tarefas")
        checklist(40f, 64f, width - 80f, List(20) { "" }, 14f)
    }.build()

    // ---------------------------------------------------------------- qualidade

    private fun sipoc(): TemplatePage = PageBuilder("A4", true).apply {
        title("SIPOC: visão macro do processo")
        infoBar(60f, listOf("Processo", "Responsável", "Data", "Revisão"), listOf(2f, 1.5f, 1f, 0.7f))
        text(margin, 112f, "Etapas do processo (P)", 10f, GRAY)
        val boxW = 130f
        val gap = (contentWidth - 5 * boxW) / 4f
        for (i in 0 until 5) {
            val x = margin + i * (boxW + gap)
            rect(x, 128f, boxW, 40f, MIST, BLUE, 1f)
            text(x + 8f, 142f, "Etapa ${i + 1}", 11f, NAVY)
            if (i < 4) arrow(x + boxW + 4f, 148f, x + boxW + gap - 4f, 148f)
        }
        table(
            margin, 184f, listOf(1f, 1.2f, 1.4f, 1.2f, 1f),
            listOf(listOf("Fornecedores (S)", "Entradas (I)", "Processo (P)", "Saídas (O)", "Clientes (C)")) + List(6) { listOf("", "", "", "", "") },
            rowH = 54f, headerH = 24f, fontSize = 11f,
        )
    }.build()

    private fun turtle(): TemplatePage = PageBuilder("A4", true).apply {
        title("Diagrama de tartaruga")
        text(width - 330f, 24f, "Processo:", 11f, GRAY)
        line(width - 262f, 38f, width - margin, 38f, GRAY, 0.8f)
        card(margin, 64f, 230f, 300f, "Entradas")
        card(588f, 64f, 230f, 300f, "Saídas")
        card(266f, 64f, 310f, 110f, "Com o quê? (equipamentos, materiais, TI)")
        rect(266f, 186f, 310f, 82f, MIST, BLUE, 1.5f)
        text(266f + 12f, 186f + 10f, "PROCESSO", 14f, NAVY)
        text(266f + 12f, 186f + 38f, "Objetivo:", 10f, GRAY)
        card(266f, 280f, 310f, 84f, "Como? (métodos, procedimentos, critérios)")
        card(margin, 376f, 397f, 195f, "Com quem? (pessoas, competências, treinamentos)")
        card(433f, 376f, 385f, 195f, "Indicadores e metas")
        arrow(254f, 226f, 264f, 226f)
        arrow(578f, 226f, 586f, 226f)
    }.build()

    private fun fmea(): TemplatePage = PageBuilder("A3", true).apply {
        title("FMEA de processo (AIAG & VDA)")
        infoBar(60f, listOf("Empresa", "Peça / processo", "Responsável", "Equipe", "Data", "Revisão"), listOf(1.3f, 1.6f, 1.2f, 1.6f, 0.8f, 0.6f))
        table(
            margin, 116f,
            listOf(1.3f, 1.3f, 1.3f, 0.35f, 1.3f, 0.35f, 1.2f, 1.2f, 0.35f, 0.4f, 1.4f, 0.8f, 0.6f),
            listOf(listOf("Etapa / função", "Modo de falha", "Efeito da falha", "S", "Causa", "O", "Controle de prevenção", "Controle de detecção", "D", "AP", "Ações recomendadas", "Resp.", "Prazo")) +
                List(18) { List(13) { "" } },
            rowH = 34f, headerH = 30f, fontSize = 9f,
        )
        text(margin, 768f, "S = severidade, O = ocorrência, D = detecção (1 a 10). AP = prioridade de ação: A (alta), M (média), B (baixa).", 10f, GRAY)
    }.build()

    private fun controlPlan(): TemplatePage = PageBuilder("A3", true).apply {
        title("Plano de controle")
        infoBar(
            60f, listOf("Nº do plano", "Nº da peça", "Descrição", "Fase (protótipo / pré-lançamento / produção)", "Cliente", "Revisão", "Data"),
            listOf(1f, 1f, 1.6f, 2.4f, 1.2f, 0.6f, 0.8f),
        )
        table(
            margin, 116f, listOf(0.5f, 1.5f, 1.2f, 0.5f, 1.3f, 1.3f, 1.3f, 1.3f, 0.6f, 0.7f, 1.2f, 1.5f),
            listOf(listOf("Nº op.", "Processo / operação", "Máquina / dispositivo", "Nº car.", "Característica do produto", "Característica do processo", "Especificação / tolerância", "Método de medição", "Amostra", "Freq.", "Método de controle", "Plano de reação")) +
                List(18) { List(12) { "" } },
            rowH = 34f, headerH = 30f, fontSize = 9f,
        )
    }.build()

    private fun a3(): TemplatePage = PageBuilder("A3", true).apply {
        title("Relatório A3")
        text(width - 520f, 24f, "Responsável:", 11f, GRAY)
        line(width - 440f, 38f, width - 300f, 38f, GRAY, 0.8f)
        text(width - 290f, 24f, "Data:", 11f, GRAY)
        line(width - 252f, 38f, width - margin, 38f, GRAY, 0.8f)
        card(margin, 64f, 560f, 150f, "1. Contexto e problema")
        card(margin, 226f, 560f, 200f, "2. Situação atual")
        card(margin, 438f, 560f, 100f, "3. Meta")
        card(margin, 550f, 560f, 268f, "4. Análise da causa raiz")
        card(607f, 64f, 560f, 250f, "5. Contramedidas")
        card(607f, 326f, 560f, 250f, "6. Plano de implementação")
        table(
            617f, 358f, listOf(3f, 1.2f, 0.9f),
            listOf(listOf("O quê", "Quem", "Quando")) + List(8) { listOf("", "", "") },
            rowH = 22f, fontSize = 9f, total = 540f,
        )
        card(607f, 588f, 560f, 230f, "7. Acompanhamento e resultados")
    }.build()

    private fun apqp(): TemplatePage = PageBuilder("A4", true).apply {
        title("APQP: planejamento avançado da qualidade")
        infoBar(60f, listOf("Projeto", "Peça", "Cliente", "Responsável", "Data"), listOf(1.5f, 1.2f, 1.2f, 1.2f, 0.8f))
        val rows = listOf(
            listOf("1. Planejar e definir", "Requisitos e expectativas do cliente"),
            listOf("", "Metas de projeto, qualidade e confiabilidade"),
            listOf("", "Plano de garantia do produto"),
            listOf("2. Projeto do produto", "DFMEA"),
            listOf("", "Desenhos e especificações"),
            listOf("", "Lista de características especiais"),
            listOf("", "Plano de protótipos"),
            listOf("3. Projeto do processo", "Fluxograma do processo"),
            listOf("", "PFMEA"),
            listOf("", "Plano de controle de pré-lançamento"),
            listOf("", "Instruções de trabalho"),
            listOf("", "Plano de estudos de MSA e capacidade"),
            listOf("4. Validação", "Corrida significativa de produção"),
            listOf("", "Estudo de capacidade do processo"),
            listOf("", "Avaliação do sistema de medição (MSA)"),
            listOf("", "Aprovação de peça de produção (PPAP)"),
            listOf("5. Retroalimentação", "Redução da variação"),
            listOf("", "Satisfação do cliente"),
            listOf("", "Lições aprendidas"),
        ).map { it + listOf("", "", "") }
        table(
            margin, 116f, listOf(1.4f, 3f, 1.2f, 0.8f, 0.9f),
            listOf(listOf("Fase", "Entrega", "Responsável", "Prazo", "Status")) + rows,
            rowH = 22f, headerH = 24f,
        )
    }.build()

    private fun ppap(): TemplatePage = PageBuilder("A4", false).apply {
        title("Controle de PPAP")
        infoBar(60f, listOf("Peça", "Cliente", "Nível de submissão", "Revisão", "Envio"), listOf(1.3f, 1.2f, 1.3f, 0.7f, 0.9f))
        val elements = listOf(
            "Registros de projeto", "Documentos de alteração de engenharia", "Aprovação de engenharia do cliente",
            "DFMEA", "Diagrama de fluxo do processo", "PFMEA", "Plano de controle",
            "Análise do sistema de medição (MSA)", "Resultados dimensionais", "Resultados de material e desempenho",
            "Estudos iniciais de processo", "Documentação de laboratório qualificado", "Relatório de aprovação de aparência (AAR)",
            "Amostra do produto", "Amostra padrão", "Auxílios de verificação",
            "Requisitos específicos do cliente", "Certificado de submissão de peça (PSW)",
        )
        val end = table(
            margin, 116f, listOf(0.4f, 3.2f, 0.9f, 0.9f, 2f),
            listOf(listOf("Nº", "Elemento", "Aplicável", "Enviado", "Observações")) +
                elements.mapIndexed { i, e -> listOf("${i + 1}", e, "☐", "☐", "") },
            rowH = 24f, headerH = 22f,
        )
        text(margin, end + 14f, "PSW:   ☐ Aprovado    ☐ Aprovado com restrições    ☐ Rejeitado", 11f)
        text(margin, end + 40f, "Responsável: ______________________    Data: ____/____/______", 11f, GRAY)
    }.build()

    // ---------------------------------------------------------------- industrial

    private fun workInstruction(): TemplatePage = PageBuilder("A4", false).apply {
        title("Instrução de trabalho")
        infoBar(60f, listOf("Código", "Revisão", "Data", "Setor / posto", "Produto"), listOf(1f, 0.7f, 0.9f, 1.4f, 1.4f))
        rect(margin, 116f, 300f, 220f, 0, GRAY, 1f)
        text(margin + 70f, 216f, "Foto ou desenho da operação", 11f, GRAY)
        card(336f, 116f, 235f, 220f, "EPIs e cuidados")
        checklist(346f, 150f, 215f, listOf("Óculos de proteção", "Luvas", "Protetor auricular", "Calçado de segurança", ""), 12f)
        val end = table(
            margin, 348f, listOf(0.4f, 2.6f, 2f, 1.4f),
            listOf(listOf("Nº", "Passo da operação", "Ponto-chave / qualidade", "Segurança")) + List(12) { listOf("${it + 1}", "", "", "") },
            rowH = 30f, headerH = 22f,
        )
        table(
            margin, end + 12f, listOf(1f, 1f, 1f),
            listOf(listOf("Elaborado por", "Revisado por", "Aprovado por"), listOf("", "", "")),
            rowH = 30f, headerH = 18f, fontSize = 9f,
        )
    }.build()

    private fun processSheet(): TemplatePage = PageBuilder("A4", false).apply {
        title("Ficha de processo")
        infoBar(60f, listOf("Código", "Processo", "Responsável", "Revisão", "Data"), listOf(0.9f, 1.6f, 1.3f, 0.7f, 0.9f))
        val labels = listOf(
            "Objetivo", "Escopo", "Entradas", "Fornecedores", "Saídas", "Clientes", "Recursos (máquinas e pessoas)",
            "Parâmetros críticos", "Documentos relacionados", "Riscos e controles", "Indicadores e metas",
        )
        table(
            margin, 116f, listOf(1f, 3f),
            listOf(listOf("Campo", "Descrição")) + labels.map { listOf(it, "") },
            rowH = 52f, headerH = 22f, fontSize = 10f,
        )
    }.build()

    // ---------------------------------------------------------------- estratégica

    private fun kpiDashboard(): TemplatePage = PageBuilder("A4", true).apply {
        title("Dashboard de indicadores")
        val w = (contentWidth - 3 * 12f) / 4f
        for (i in 0 until 4) {
            val x = margin + i * (w + 12f)
            rect(x, 60f, w, 80f, MIST, BLUE, 1f)
            text(x + 8f, 66f, "Indicador ${i + 1}", 11f, NAVY)
            text(x + 8f, 92f, "Meta:", 10f, GRAY)
            text(x + 8f, 112f, "Realizado:", 10f, GRAY)
        }
        val months = listOf("Jan", "Fev", "Mar", "Abr", "Mai", "Jun", "Jul", "Ago", "Set", "Out", "Nov", "Dez")
        table(
            margin, 156f, listOf(2.2f, 0.8f) + List(12) { 0.6f } + listOf(1f),
            listOf(listOf("Indicador", "Meta") + months + listOf("Resp.")) + List(8) { List(15) { "" } },
            rowH = 28f, headerH = 22f, fontSize = 9f,
        )
        card(margin, 420f, 391f, 151f, "Tendência")
        card(427f, 420f, 391f, 151f, "Análise e ações")
    }.build()

    private fun riskMatrix(): TemplatePage = PageBuilder("A4", true).apply {
        title("Matriz de riscos")
        val cell = 56f
        val ox = 70f
        val oy = 100f
        for (r in 0 until 5) {
            val p = 5 - r
            text(52f, oy + r * cell + 20f, "$p", 13f, NAVY)
            for (c in 0 until 5) {
                val i = c + 1
                val score = p * i
                val fill = when {
                    score <= 4 -> 0xFF86EFAC
                    score <= 9 -> 0xFFFDE047
                    score <= 14 -> 0xFFFDBA74
                    else -> 0xFFF87171
                }.toInt()
                rect(ox + c * cell, oy + r * cell, cell, cell, fill, GRAY, 0.8f)
                text(ox + c * cell + 20f, oy + r * cell + 18f, "$score", 14f, 0xFF334155.toInt())
            }
        }
        for (c in 0 until 5) text(ox + c * cell + 24f, oy + 5 * cell + 6f, "${c + 1}", 13f, NAVY)
        text(24f, oy - 18f, "Probabilidade", 10f, GRAY)
        text(ox + 100f, oy + 5 * cell + 28f, "Impacto", 11f, GRAY)
        text(24f, 450f, "Nível = probabilidade x impacto", 10f, GRAY)
        text(24f, 466f, "1 a 4 baixo, 5 a 9 médio, 10 a 14 alto, 15 a 25 crítico", 10f, GRAY)
        table(
            380f, 100f, listOf(2f, 0.4f, 0.4f, 0.6f, 2f, 0.9f),
            listOf(listOf("Risco", "P", "I", "Nível", "Tratamento", "Resp.")) + List(14) { List(6) { "" } },
            rowH = 28f, headerH = 22f, fontSize = 9f, total = 438f,
        )
    }.build()

    // ---------------------------------------------------------------- projetos

    private fun gantt(): TemplatePage = PageBuilder("A4", true).apply {
        title("Cronograma (Gantt)")
        infoBar(60f, listOf("Projeto", "Responsável", "Início", "Fim"), listOf(2.5f, 1.5f, 0.9f, 0.9f))
        val end = table(
            margin, 116f, listOf(3.2f, 1.2f, 0.9f, 0.9f) + List(12) { 0.5f },
            listOf(listOf("Atividade", "Resp.", "Início", "Fim") + List(12) { "S${it + 1}" }) + List(16) { List(16) { "" } },
            rowH = 22f, headerH = 22f, fontSize = 9f,
        )
        text(margin, end + 10f, "Desenhe as barras de cada atividade com a ferramenta de formas (retângulo).", 10f, GRAY)
    }.build()

    private fun fiveW2H(): TemplatePage = PageBuilder("A4", true).apply {
        title("Plano de ação 5W2H")
        table(
            margin, 64f, listOf(2.4f, 1.8f, 1.2f, 1f, 1.1f, 2f, 0.9f, 0.8f),
            listOf(listOf("O quê (What)", "Por quê (Why)", "Onde (Where)", "Quando (When)", "Quem (Who)", "Como (How)", "Quanto (How much)", "Status")) +
                List(14) { List(8) { "" } },
            rowH = 30f, headerH = 26f, fontSize = 10f,
        )
    }.build()

    // ---------------------------------------------------------------- novos (v1.1.0)

    private fun auditProcess(): TemplatePage = PageBuilder("A4", true).apply {
        title("Auditoria de processo")
        infoBar(60f, listOf("Processo", "Área auditada", "Auditor", "Auditado", "Data", "Norma / referência"), listOf(1.4f, 1.2f, 1.1f, 1.1f, 0.8f, 1.3f))
        table(
            margin, 116f, listOf(0.4f, 2.6f, 0.9f, 2.2f, 2f),
            listOf(listOf("Nº", "Requisito / pergunta", "Atende (S / N / NA)", "Evidência objetiva", "Ação / comentário")) + List(12) { listOf("", "", "", "", "") },
            rowH = 28f, headerH = 26f, fontSize = 10f,
        )
        table(
            margin, 492f, listOf(1f, 1f, 1f, 1f, 1.6f),
            listOf(listOf("Itens avaliados", "Conformes", "Não conformes", "% de atendimento", "Resultado / classificação"), listOf("", "", "", "", "")),
            rowH = 30f, headerH = 20f, fontSize = 9f,
        )
        text(margin, 560f, "% de atendimento = conformes / (conformes + não conformes). Itens NA ficam fora da conta.", 10f, GRAY)
    }.build()

    private fun auditProduct(): TemplatePage = PageBuilder("A4", true).apply {
        title("Auditoria de produto")
        infoBar(60f, listOf("Peça", "Cliente", "Lote", "Quantidade auditada", "Auditor", "Data"), listOf(1.4f, 1.2f, 0.8f, 1f, 1.1f, 0.8f))
        table(
            margin, 116f, listOf(0.4f, 1.8f, 1.8f, 1.2f, 0.8f, 0.8f, 0.8f, 0.8f),
            listOf(listOf("Nº", "Característica", "Especificação / critério", "Método", "Amostra 1", "Amostra 2", "Amostra 3", "OK / NOK")) + List(12) { List(8) { "" } },
            rowH = 26f, headerH = 24f, fontSize = 10f,
        )
        card(margin, 464f, 391f, 108f, "Disposição (aprovado, retido, segregado)")
        card(427f, 464f, 391f, 108f, "Observações e ações")
    }.build()

    private fun d8(): TemplatePage = PageBuilder("A4", false).apply {
        title("Relatório 8D")
        infoBar(60f, listOf("Nº do 8D", "Cliente / origem", "Peça", "Data de abertura", "Responsável"), listOf(0.9f, 1.3f, 1.1f, 1f, 1.2f))
        val gap = 4f
        var y = 112f
        listOf(
            "D1. Equipe" to 56f,
            "D2. Descrição do problema (o quê, onde, quando, quanto)" to 80f,
            "D3. Ações de contenção" to 80f,
            "D4. Causa raiz (ocorrência e escape)" to 100f,
            "D5. Ações corretivas escolhidas" to 90f,
            "D6. Implementação e validação" to 80f,
            "D7. Prevenção de recorrência (FMEA, plano de controle, lições aprendidas)" to 80f,
            "D8. Encerramento e reconhecimento da equipe" to 60f,
        ).forEach { (name, h) ->
            card(margin, y, contentWidth, h, name)
            y += h + gap
        }
    }.build()

    private fun fiveWhys(): TemplatePage = PageBuilder("A4", false).apply {
        title("5 Porquês")
        infoBar(60f, listOf("Processo / peça", "Responsável", "Data"), listOf(2f, 1.4f, 0.8f))
        card(margin, 114f, contentWidth, 70f, "Problema (descreva o fato observado)", MIST)
        var y = 200f
        for (i in 1..5) {
            rect(margin, y, contentWidth, 56f, 0, GRAY, 1f)
            rect(margin, y, 90f, 56f, MIST, BLUE, 1f)
            text(margin + 10f, y + 20f, "Por quê $i?", 12f, NAVY)
            if (i < 5) arrow(width / 2f, y + 56f, width / 2f, y + 72f)
            y += 72f
        }
        card(margin, y - 8f, contentWidth, 64f, "Causa raiz", MIST)
        table(
            margin, y + 66f, listOf(3f, 1.2f, 0.9f),
            listOf(listOf("Ação", "Responsável", "Prazo")) + List(3) { listOf("", "", "") },
            rowH = 24f, headerH = 22f,
        )
    }.build()

    private fun ishikawa(): TemplatePage = PageBuilder("A4", true).apply {
        title("Diagrama de Ishikawa (6M)")
        text(width - 330f, 24f, "Data:", 11f, GRAY)
        line(width - 292f, 38f, width - margin, 38f, GRAY, 0.8f)
        val cardW = 200f
        val gap = 8f
        val top = listOf("Máquina", "Método", "Material")
        val bottom = listOf("Mão de obra", "Medição", "Meio ambiente")
        val spineY = 303f
        for (i in 0 until 3) {
            val x = margin + i * (cardW + gap)
            card(x, 60f, cardW, 190f, top[i])
            line(x + cardW / 2f, 250f, x + cardW / 2f + 26f, spineY, BLUE, 1.5f)
            card(x, 356f, cardW, 190f, bottom[i])
            line(x + cardW / 2f, 356f, x + cardW / 2f + 26f, spineY, BLUE, 1.5f)
        }
        arrow(margin, spineY, 650f, spineY, NAVY, 3f)
        rect(654f, 240f, 164f, 126f, MIST, BLUE, 1.5f)
        text(664f, 250f, "EFEITO / PROBLEMA", 11f, NAVY)
        text(margin, 560f, "Escreva as causas em cada família e marque as mais prováveis para verificar no local.", 10f, GRAY)
    }.build()

    private fun rnc(): TemplatePage = PageBuilder("A4", false).apply {
        title("Relatório de não conformidade (RNC)")
        infoBar(60f, listOf("Nº da RNC", "Data", "Peça", "Lote", "Quantidade", "Detectado por"), listOf(0.9f, 0.8f, 1.2f, 0.8f, 0.9f, 1.2f))
        card(margin, 114f, contentWidth, 80f, "Descrição da não conformidade")
        card(margin, 202f, contentWidth, 120f, "Evidências (fotos, medições, desenho)")
        card(margin, 330f, contentWidth, 70f, "Contenção imediata")
        card(margin, 408f, 270f, 140f, "Disposição")
        checklist(margin + 10f, 440f, 250f, listOf("Sucata", "Retrabalho", "Aceitar com concessão", "Devolver ao fornecedor", "Reinspeção 100%"), 11f)
        card(302f, 408f, 269f, 140f, "Causa raiz")
        table(
            margin, 558f, listOf(3f, 1.2f, 0.9f),
            listOf(listOf("Ação corretiva / preventiva", "Responsável", "Prazo")) + List(5) { listOf("", "", "") },
            rowH = 24f, headerH = 22f,
        )
        table(
            margin, 712f, listOf(1f, 1f, 1f),
            listOf(listOf("Qualidade", "Produção", "Engenharia"), listOf("", "", "")),
            rowH = 40f, headerH = 18f, fontSize = 9f,
        )
    }.build()

    private fun oee(): TemplatePage = PageBuilder("A4", true).apply {
        title("Indicadores OEE")
        infoBar(60f, listOf("Máquina / linha", "Produto", "Turno", "Período", "Responsável"), listOf(1.4f, 1.3f, 0.7f, 1f, 1.2f))
        table(
            margin, 116f, listOf(2.2f, 0.9f, 2.6f),
            listOf(
                listOf("Item", "Valor", "Como calcular"),
                listOf("Tempo planejado (min)", "", ""),
                listOf("Paradas (min)", "", ""),
                listOf("Tempo operando (min)", "", "planejado - paradas"),
                listOf("Disponibilidade (%)", "", "operando / planejado"),
                listOf("Produção total (peças)", "", ""),
                listOf("Tempo de ciclo ideal (s)", "", ""),
                listOf("Performance (%)", "", "ciclo ideal x total / (operando x 60)"),
                listOf("Peças boas", "", ""),
                listOf("Qualidade (%)", "", "boas / total"),
                listOf("OEE (%)", "", "disponib. x perform. x qualidade"),
            ),
            rowH = 26f, headerH = 22f, fontSize = 10f, total = 500f,
        )
        val labels = listOf("Disponibilidade", "Performance", "Qualidade", "OEE")
        labels.forEachIndexed { i, name ->
            val y = 116f + i * 72f
            rect(540f, y, 278f, 64f, if (i == 3) MIST else 0, BLUE, if (i == 3) 1.5f else 1f)
            text(552f, y + 8f, name, 12f, NAVY)
            text(552f, y + 34f, "%", 12f, GRAY)
        }
        table(
            margin, 420f, listOf(1.2f, 1f, 1f, 1f, 1f, 2.6f),
            listOf(listOf("Dia / semana", "Disponib.", "Perform.", "Qualidade", "OEE", "Principal perda e ação")) + List(5) { List(6) { "" } },
            rowH = 22f, headerH = 22f, fontSize = 9f,
        )
        text(margin, 566f, "Perdas: paradas (disponibilidade), velocidade reduzida (performance) e refugo ou retrabalho (qualidade).", 10f, GRAY)
    }.build()

    private fun pcp(): TemplatePage = PageBuilder("A4", true).apply {
        title("Planejamento e controle da produção (PCP)")
        infoBar(60f, listOf("Período", "Setor", "Responsável", "Capacidade diária (h)", "Turnos"), listOf(1.2f, 1.2f, 1.2f, 1f, 0.6f))
        table(
            margin, 116f, listOf(0.8f, 1.8f, 0.8f, 0.8f, 0.7f, 1.2f, 0.8f, 0.8f, 0.9f),
            listOf(listOf("OP", "Produto", "Planejado", "Produzido", "% plano", "Máquina / linha", "Início", "Entrega", "Status")) + List(12) { List(9) { "" } },
            rowH = 24f, headerH = 24f, fontSize = 10f,
        )
        card(margin, 464f, 391f, 108f, "Capacidade x demanda (gargalos)")
        card(427f, 464f, 391f, 108f, "Backlog e pendências")
    }.build()
}
