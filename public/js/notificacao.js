const NOTIFICACOES_URL = `${location.protocol}//${location.hostname}:8080/notificacoes/config`;

const EVENTOS_POR_CAMPO = {
    notUp: "UPLOAD",
    notFUp: "ERROR",
    notMS: "PASSWORD_CHANGED",
    notMI: "PROFILE_UPDATED"
};

const CAMPOS = ["notSlack", ...Object.keys(EVENTOS_POR_CAMPO)];

const REGEX_WEBHOOK = /^https:\/\/hooks\.slack\.com\/services\/[A-Za-z0-9_-]+(\/[A-Za-z0-9_-]+)+$/;

let preferenciasOriginais = {};
let eventosSemInterruptor = [];
let preferenciasCarregadas = false;
let editando = false;

let webhookConfigurado = false;
let webhookMascarado = "";
let removerWebhook = false;


function campo(id) {
    return document.getElementById(id);
}

function webhookDigitado() {
    return campo("campoWebhook").value.trim();
}

function haveraWebhook() {
    return webhookDigitado() !== "" || (webhookConfigurado && !removerWebhook);
}


function atualizarStatusWebhook() {
    const status = campo("status-webhook");

    if (webhookDigitado() !== "") {
        status.textContent = "Novo webhook será salvo ao clicar em “Salvar alterações”.";
        status.className = "status-webhook pendente";
    } else if (removerWebhook) {
        status.textContent = "O webhook será removido ao salvar. Você deixará de receber avisos.";
        status.className = "status-webhook pendente";
    } else if (webhookConfigurado) {
        status.textContent = "✓ Slack conectado: " + webhookMascarado;
        status.className = "status-webhook conectado";
    } else {
        status.textContent = "Nenhum webhook cadastrado. Você só receberá avisos depois de cadastrar o seu.";
        status.className = "status-webhook";
    }
}

function atualizarBotoesWebhook() {
    campo("btn-remover-webhook").style.display =
        (editando && webhookConfigurado && !removerWebhook) ? "inline-block" : "none";
}


function definirCamposHabilitados(habilitado) {
    editando = habilitado;

    CAMPOS.forEach(function (id) {
        campo(id).disabled = !habilitado;
    });
    campo("campoWebhook").disabled = !habilitado;

    campo("btn-editar-notificacoes").style.display = habilitado ? "none" : "inline-block";
    campo("btn-salvar-notificacoes").style.display = habilitado ? "inline-block" : "none";
    campo("btn-cancelar-notificacoes").style.display = habilitado ? "inline-block" : "none";

    atualizarBotoesWebhook();
}

function editarInformacoes() {
    if (!preferenciasCarregadas) {
        mostrarPopup("Ainda não foi possível carregar suas preferências. Recarregue a página.", false);
        return;
    }
    definirCamposHabilitados(true);
}

function bloquearCampos() {
    definirCamposHabilitados(false);
}


function aplicarPreferencias(dados) {
    const eventos = dados.events || [];
    const eventosDaTela = Object.values(EVENTOS_POR_CAMPO);

    webhookConfigurado = Boolean(dados.slackWebhookConfigured);
    webhookMascarado = dados.slackWebhookMasked || "";
    removerWebhook = false;
    campo("campoWebhook").value = "";

    campo("notSlack").checked = Boolean(dados.notificationsEnabled && dados.slackEnabled && webhookConfigurado);

    Object.entries(EVENTOS_POR_CAMPO).forEach(function ([id, evento]) {
        campo(id).checked = eventos.includes(evento);
    });

    eventosSemInterruptor = eventos.filter(function (evento) {
        return !eventosDaTela.includes(evento);
    });

    CAMPOS.forEach(function (id) {
        preferenciasOriginais[id] = campo(id).checked;
    });

    preferenciasCarregadas = true;
    atualizarStatusWebhook();
    atualizarBotoesWebhook();
}

function montarPayload() {
    const principal = campo("notSlack").checked;

    const eventos = Object.entries(EVENTOS_POR_CAMPO)
        .filter(function ([id]) { return campo(id).checked; })
        .map(function ([, evento]) { return evento; })
        .concat(eventosSemInterruptor);

    let slackWebhookUrl = null;
    if (webhookDigitado() !== "") {
        slackWebhookUrl = webhookDigitado();
    } else if (removerWebhook) {
        slackWebhookUrl = "";
    }

    return {
        notificationsEnabled: principal,
        slackEnabled: principal,
        events: eventos,
        slackWebhookUrl: slackWebhookUrl
    };
}


async function carregarPreferencias() {
    try {
        const resposta = await fetch(NOTIFICACOES_URL, { credentials: "include" });

        if (resposta.status === 401 || resposta.status === 403) {
            window.location.href = "autenticacao.html";
            return;
        }

        if (!resposta.ok) {
            throw new Error("HTTP " + resposta.status);
        }

        aplicarPreferencias(await resposta.json());
    } catch (erro) {
        console.error("Erro ao carregar preferências:", erro);
        mostrarPopup("Não foi possível carregar suas preferências agora.", false);
    }
}


function removerWebhookCadastrado() {
    removerWebhook = true;
    campo("campoWebhook").value = "";
    campo("notSlack").checked = false;
    atualizarStatusWebhook();
    atualizarBotoesWebhook();
}


async function enviarTeste() {
    const digitado = webhookDigitado();

    if (digitado !== "" && !REGEX_WEBHOOK.test(digitado)) {
        mostrarPopup("Esse link não parece um webhook do Slack. Ele começa com https://hooks.slack.com/services/", false);
        return;
    }

    if (digitado === "" && !haveraWebhook()) {
        mostrarPopup("Cole o link do seu webhook para testar.", false);
        return;
    }

    const botao = campo("btn-testar-webhook");
    botao.disabled = true;

    try {
        const resposta = await fetch(NOTIFICACOES_URL + "/teste", {
            method: "POST",
            credentials: "include",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ slackWebhookUrl: digitado === "" ? null : digitado })
        });

        if (resposta.ok) {
            mostrarPopup("Mensagem de teste enviada! Confira o seu Slack.", true);
        } else if (resposta.status === 401 || resposta.status === 403) {
            mostrarPopup("Sua sessão expirou. Faça login novamente.", false);
        } else if (resposta.status === 400) {
            mostrarPopup("Webhook inválido ou não cadastrado.", false);
        } else {
            mostrarPopup("O Slack não aceitou a mensagem. Confira se o webhook ainda existe.", false);
        }
    } catch (erro) {
        console.error("Erro ao enviar teste:", erro);
        mostrarPopup("Erro ao conectar com o servidor.", false);
    } finally {
        botao.disabled = false;
    }
}


async function salvarAlteracoes() {
    const digitado = webhookDigitado();

    if (digitado !== "" && !REGEX_WEBHOOK.test(digitado)) {
        mostrarPopup("Esse link não parece um webhook do Slack. Ele começa com https://hooks.slack.com/services/", false);
        return;
    }

    if (campo("notSlack").checked && !haveraWebhook()) {
        mostrarPopup("Cadastre o webhook do seu Slack antes de ativar as notificações.", false);
        return;
    }

    const botaoSalvar = campo("btn-salvar-notificacoes");
    botaoSalvar.disabled = true;

    try {
        const resposta = await fetch(NOTIFICACOES_URL, {
            method: "POST",
            credentials: "include",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify(montarPayload())
        });

        if (resposta.status === 401 || resposta.status === 403) {
            mostrarPopup("Sua sessão expirou. Faça login novamente.", false);
            return;
        }

        if (resposta.status === 400) {
            mostrarPopup("Webhook do Slack inválido. Confira o link e tente novamente.", false);
            return;
        }

        if (!resposta.ok) {
            console.error("Falha ao salvar preferências. Status HTTP:", resposta.status);
            mostrarPopup("Não foi possível salvar suas preferências. Tente novamente.", false);
            return;
        }

        aplicarPreferencias(await resposta.json());
        bloquearCampos();
        mostrarPopup("Preferências atualizadas!", true);
    } catch (erro) {
        console.error("Erro ao salvar preferências:", erro);
        mostrarPopup("Erro ao conectar com o servidor.", false);
    } finally {
        botaoSalvar.disabled = false;
    }
}


function cancelarAlteracoes() {
    CAMPOS.forEach(function (id) {
        campo(id).checked = preferenciasOriginais[id];
    });

    removerWebhook = false;
    campo("campoWebhook").value = "";

    bloquearCampos();
    atualizarStatusWebhook();
}


document.addEventListener("DOMContentLoaded", function () {

    campo("form-notificacoes").addEventListener("submit", function (event) {
        event.preventDefault();
        salvarAlteracoes();
    });

    campo("btn-cancelar-notificacoes").addEventListener("click", cancelarAlteracoes);
    campo("btn-remover-webhook").addEventListener("click", removerWebhookCadastrado);
    campo("btn-testar-webhook").addEventListener("click", enviarTeste);
    campo("campoWebhook").addEventListener("input", atualizarStatusWebhook);

    atualizarStatusWebhook();
    carregarPreferencias();
});
