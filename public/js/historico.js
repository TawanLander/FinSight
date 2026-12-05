let listaArquivos = [];
const S3_URL = `${location.protocol}//${location.hostname}:8080/bucket`;

function formatarTamanho(tamanho) {
    if (tamanho === null || tamanho === undefined) {
        return "Não informado";
    }

    const bytes = Number(tamanho);
    if (!Number.isFinite(bytes)) {
        return "Não informado";
    }

    if (bytes < 1024) {
        return `${bytes} B`;
    }

    if (bytes < 1024 * 1024) {
        return `${(bytes / 1024).toFixed(1)} KB`;
    }

    return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
}

function formatarData(data) {
    if (!data) {
        return "Não informada";
    }

    const dataFormatada = new Date(data);
    if (Number.isNaN(dataFormatada.getTime())) {
        return "Não informada";
    }

    return dataFormatada.toLocaleString("pt-BR");
}

function extrairExtensao(nomeArquivo) {
    if (!nomeArquivo || !nomeArquivo.includes(".")) {
        return "ARQ";
    }
    return nomeArquivo.split(".").pop().toUpperCase();
}

async function baixarArquivo(idArquivo, nomeArquivo) {
    if (!nomeArquivo) {
        nomeArquivo = "arquivo.xlsx";
    }

    try {
        const resposta = await fetch(`${S3_URL}/${idArquivo}`, { credentials: "include" });

        if (!resposta.ok) {
            mostrarPopup(
                resposta.status === 404 ? "Arquivo não encontrado." : "Erro ao baixar o arquivo.",
                false
            );
            return;
        }

        const blob = await resposta.blob();
        const url = URL.createObjectURL(blob);
        const link = document.createElement("a");
        link.href = url;
        link.download = nomeArquivo;
        document.body.appendChild(link);
        link.click();
        link.remove();
        URL.revokeObjectURL(url);

        mostrarPopup(`Download de "${nomeArquivo}" concluído!`, true, "Download concluído");
    } catch (erro) {
        console.log("Erro ao baixar:", erro);
        mostrarPopup("Erro ao conectar com o servidor", false);
    }
}

function deletarArquivo(elementoBotao, idArquivo, nomeArquivo) {
    if (!nomeArquivo) {
        nomeArquivo = "o arquivo";
    }

    mostrarConfirmacao(
        "Deletar arquivo",
        `Deseja realmente deletar ${nomeArquivo}?`,
        "Deletar",
        async function () {
            try {
                let resposta = await fetch(`${S3_URL}/${idArquivo}`, {
                    method: "DELETE",
                    credentials: "include"
                });

                if (resposta.ok) {
                    if (elementoBotao) {
                        let linha = elementoBotao.closest("tr");
                        if (linha) {
                            linha.remove();
                        }
                    }

                    listaArquivos = listaArquivos.filter(function (arq) {
                        return arq.id != idArquivo;
                    });

                    let corpoTabela = document.getElementById("corpo-tabela-historico");
                    if (corpoTabela && corpoTabela.querySelectorAll("tr").length === 0) {
                        mostrarMensagemHistorico("Você ainda não enviou nenhum arquivo. Deseja enviar um agora?", true);
                    }

                    mostrarPopup("Arquivo deletado com sucesso!", true, "Arquivo deletado");
                } else {
                    mostrarPopup("Erro ao deletar o arquivo", false);
                }
            } catch (erro) {
                console.log("Erro:", erro);
                mostrarPopup("Erro ao conectar com o servidor", false);
            }
        }
    );
}

function mostrarMensagemHistorico(mensagem, mostrarBotaoEnvio) {
    const corpoTabela = document.getElementById("corpo-tabela-historico");
    corpoTabela.innerHTML = "";

    const linha = document.createElement("tr");
    const celula = document.createElement("td");
    celula.colSpan = 4;
    celula.className = "mensagem-historico";

    const texto = document.createElement("p");
    texto.textContent = mensagem;
    celula.appendChild(texto);

    if (mostrarBotaoEnvio) {
        const botao = document.createElement("a");
        botao.href = "envio.html";
        botao.className = "btn btn-primario";
        botao.textContent = "Enviar um arquivo";
        celula.appendChild(botao);
    }

    linha.appendChild(celula);
    corpoTabela.appendChild(linha);
}

function exibirArquivos(arquivos) {
    const corpoTabela = document.getElementById("corpo-tabela-historico");
    corpoTabela.innerHTML = "";

    if (!arquivos || arquivos.length === 0) {
        mostrarMensagemHistorico("Nenhum arquivo encontrado.", false);
        return;
    }

    arquivos.forEach(function (arquivo) {
        const linha = document.createElement("tr");

        const colunaNome = document.createElement("td");
        const itemArquivo = document.createElement("div");
        itemArquivo.className = "item-arquivo";

        const nomeArquivo = arquivo.nome_arquivo || "Nome não informado";
        const extensao = extrairExtensao(nomeArquivo);

        const badgeExt = document.createElement("span");
        badgeExt.className = "icone-extensao";
        badgeExt.textContent = extensao;

        const spanNome = document.createElement("span");
        spanNome.textContent = nomeArquivo;

        itemArquivo.appendChild(badgeExt);
        itemArquivo.appendChild(spanNome);
        colunaNome.appendChild(itemArquivo);

        const colunaData = document.createElement("td");
        colunaData.textContent = formatarData(arquivo.data_hora_envio);
        colunaData.className = "coluna-data";

        const colunaTamanho = document.createElement("td");
        colunaTamanho.textContent = formatarTamanho(arquivo.tamanho_arquivo);

        const colunaAcoes = document.createElement("td");
        const containerAcoes = document.createElement("div");
        containerAcoes.className = "acoes-linha";

        const btnBaixar = document.createElement("button");
        btnBaixar.type = "button";
        btnBaixar.className = "btn-acao-tabela btn-baixar";
        btnBaixar.title = "Baixar arquivo";
        btnBaixar.innerHTML = `
            <svg xmlns="http://www.w3.org/2000/svg" width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"></path>
                <polyline points="7 10 12 15 17 10"></polyline>
                <line x1="12" y1="15" x2="12" y2="3"></line>
            </svg>
            <span>Baixar</span>
        `;
        btnBaixar.onclick = function () {
            baixarArquivo(arquivo.id, arquivo.nome_arquivo);
        };

        const btnDeletar = document.createElement("button");
        btnDeletar.type = "button";
        btnDeletar.className = "btn-acao-tabela btn-deletar";
        btnDeletar.title = "Deletar arquivo";
        btnDeletar.innerHTML = `
            <svg xmlns="http://www.w3.org/2000/svg" width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                <polyline points="3 6 5 6 21 6"></polyline>
                <path d="M19 6v14a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V6m3 0V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2"></path>
                <line x1="10" y1="11" x2="10" y2="17"></line>
                <line x1="14" y1="11" x2="14" y2="17"></line>
            </svg>
            <span>Deletar</span>
        `;
        btnDeletar.onclick = function () {
            deletarArquivo(btnDeletar, arquivo.id, nomeArquivo);
        };

        containerAcoes.appendChild(btnBaixar);
        containerAcoes.appendChild(btnDeletar);
        colunaAcoes.appendChild(containerAcoes);

        linha.appendChild(colunaNome);
        linha.appendChild(colunaData);
        linha.appendChild(colunaTamanho);
        linha.appendChild(colunaAcoes);

        corpoTabela.appendChild(linha);
    });
}

function buscarArquivo() {
    const campoBusca = document.getElementById("campo-busca");
    if (!campoBusca) return;

    const termo = campoBusca.value.toLowerCase().trim();
    if (!termo) {
        exibirArquivos(listaArquivos);
        return;
    }

    const arquivosFiltrados = listaArquivos.filter(function (arq) {
        return (arq.nome_arquivo || "").toLowerCase().includes(termo);
    });

    exibirArquivos(arquivosFiltrados);
}

async function carregarHistorico() {
    try {
        let resposta = await fetch(`${S3_URL}`, { credentials: "include" });

        if (!resposta.ok) {
            throw new Error("Erro ao consultar histórico.");
        }

        let arquivos = await resposta.json();
        // o S3 devolve {id, size, lastModified, nome?}; a tela usa nome_arquivo, tamanho_arquivo e data_hora_envio
        listaArquivos = arquivos.map(function (a) {
            return {
                id: a.id,
                nome_arquivo: a.nome || a.nome_arquivo || null,
                tamanho_arquivo: a.size,
                data_hora_envio: a.lastModified
            };
        });

        if (listaArquivos.length === 0) {
            mostrarMensagemHistorico(
                "Você ainda não enviou nenhum arquivo. Deseja enviar um agora?",
                true
            );
            return;
        }

        exibirArquivos(listaArquivos);
    } catch (erro) {
        console.log("Erro ao carregar histórico:", erro);
        mostrarMensagemHistorico(
            "Não foi possível carregar o histórico de arquivos.",
            false
        );
    }
}

async function excluirArquivo(id) {
    try {
        const resposta = await fetch(`/historico/arquivos/${id}`, { method: "DELETE" });
        const dados = await resposta.json().catch(function () {
            return {};
        });

        if (!resposta.ok) {
            throw new Error(dados.erro || "Não foi possível excluir o arquivo.");
        }

        mostrarPopup(dados.mensagem || "Arquivo excluído do histórico com sucesso", true);
        carregarHistorico();
    } catch (erro) {
        console.error("Erro ao excluir arquivo:", erro);
        mostrarPopup(erro.message || "Não foi possível excluir o arquivo.", false);
    }
}

function confirmarExclusao(id, nomeArquivo) {
    mostrarConfirmacao(
        "Excluir arquivo",
        `Tem certeza que deseja excluir "${nomeArquivo || "este arquivo"}" do histórico? Esta ação não pode ser desfeita.`,
        "Excluir",
        function () {
            excluirArquivo(id);
        }
    );
}

document.addEventListener("DOMContentLoaded", carregarHistorico);