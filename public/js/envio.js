const TAMANHO_MAXIMO_ARQUIVO = 10 * 1024 * 1024;
const EXTENSOES_PERMITIDAS = [".xlsx", ".xls", ".csv"];

function obterElementosEnvio() {
    return {
        campoArquivo: document.getElementById("campo-arquivo"),
        nomeArquivo: document.getElementById("nome-arquivo-selecionado"),
        botaoSubstituir: document.getElementById("btn-substituir-arquivo"),
        botaoEnviar: document.getElementById("btn-enviar-arquivo")
    };
}

function validarArquivo(arquivo) {
    const ultimoPonto = arquivo.name.lastIndexOf(".");
    const extensao = ultimoPonto >= 0 ? arquivo.name.slice(ultimoPonto).toLowerCase() : "";

    if (!EXTENSOES_PERMITIDAS.includes(extensao)) {
        return "Formato inválido. Selecione um arquivo .xlsx, .xls ou .csv.";
    }

    if (arquivo.size > TAMANHO_MAXIMO_ARQUIVO) {
        return "O arquivo deve ter no máximo 10 MB.";
    }

    return "";
}

function atualizarArquivoSelecionado() {
    const elementos = obterElementosEnvio();
    const arquivo = elementos.campoArquivo.files[0];

    if (!arquivo) {
        elementos.nomeArquivo.textContent = "Nenhum arquivo selecionado.";
        return;
    }

    const erro = validarArquivo(arquivo);
    if (erro) {
        elementos.campoArquivo.value = "";
        elementos.nomeArquivo.textContent = "Nenhum arquivo selecionado.";
        mostrarPopup(erro, false);
        return;
    }

    elementos.nomeArquivo.textContent = arquivo.name;
}

function limparArquivoSelecionado() {
    const elementos = obterElementosEnvio();
    elementos.campoArquivo.value = "";
    elementos.nomeArquivo.textContent = "Nenhum arquivo selecionado.";
}

async function enviarArquivo() {
    const elementos = obterElementosEnvio();
    const arquivo = elementos.campoArquivo.files[0];

    if (!arquivo) {
        mostrarPopup("Selecione um arquivo antes de enviar.", false);
        return;
    }

    const erro = validarArquivo(arquivo);
    if (erro) {
        mostrarPopup(erro, false);
        return;
    }

    try {
        const formData = new FormData();
        formData.append("file", arquivo);

        // sem definir Content-Type: o navegador gera o boundary do multipart
        let resposta = await fetch("http://54.236.205.242:8080/bucket", {
            method: "POST",
            credentials: "include",
            body: formData
        });

        if (resposta.ok) {
            limparArquivoSelecionado();
            mostrarPopup("Arquivo enviado com sucesso!", true);

            setTimeout(function () {
                window.location.href = "historico.html";
            }, 1500);
        } else {
            mostrarPopup(resposta.status === 401 ? "Sessão expirada. Faça login novamente." : "Erro ao enviar o arquivo (" + resposta.status + ").", false);
        }
    } catch (erro) {
        console.log("Erro:", erro);
        mostrarPopup("Erro ao conectar com o servidor.", false);
    }
}

document.addEventListener("DOMContentLoaded", function () {
    const elementos = obterElementosEnvio();
    elementos.campoArquivo.addEventListener("change", atualizarArquivoSelecionado);
    elementos.botaoSubstituir.addEventListener("click", function () {
        elementos.campoArquivo.click();
    });
    elementos.botaoEnviar.addEventListener("click", enviarArquivo);
});