const NOTIFICACOES_URL = `${location.protocol}//${location.hostname}:8080/notificacoes/config`;

const EVENTOS_POR_CAMPO = {
    notUp: "UPLOAD",
    notFUp: "ERROR",
    notMS: "PASSWORD_CHANGED",
    notMI: "PROFILE_UPDATED"
};

const CAMPOS = ["notSlack", ...Object.keys(EVENTOS_POR_CAMPO)];

let preferenciasOriginais = {};
let eventosSemInterruptor = [];
let preferenciasCarregadas = false;


function campo(id) {
    return document.getElementById(id);
}

function definirCamposHabilitados(habilitado) {
    CAMPOS.forEach(function (id) {
        campo(id).disabled = !habilitado;
    });

    campo("btn-editar-notificacoes").style.display = habilitado ? "none" : "inline-block";
    campo("btn-salvar-notificacoes").style.display = habilitado ? "inline-block" : "none";
    campo("btn-cancelar-notificacoes").style.display = habilitado ? "inline-block" : "none";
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

    campo("notSlack").checked = dados.notificationsEnabled && dados.slackEnabled;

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
}

// Tela -> backend
function montarPayload() {
    const principal = campo("notSlack").checked;

    const eventos = Object.entries(EVENTOS_POR_CAMPO)
        .filter(function ([id]) { return campo(id).checked; })
        .map(function ([, evento]) { return evento; })
        .concat(eventosSemInterruptor);

    return {
        notificationsEnabled: principal,
        slackEnabled: principal,
        events: eventos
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

        const dados = await resposta.json();
        aplicarPreferencias(dados);

        if (!dados.slackConfiguredOnServer) {
            mostrarPopup(
                "O Slack ainda não foi configurado no servidor. Suas preferências serão salvas, mas nenhuma mensagem será enviada.",
                false,
                "Slack não configurado"
            );
        }
    } catch (erro) {
        console.error("Erro ao carregar preferências:", erro);
        mostrarPopup("Não foi possível carregar suas preferências agora.", false);
    }
}


async function salvarAlteracoes() {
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

        if (!resposta.ok) {
            console.error("Falha ao salvar preferências. Status HTTP:", resposta.status);
            mostrarPopup("Não foi possível salvar suas preferências. Tente novamente.", false);
            return;
        }

        // Re-sincroniza com o que o servidor realmente gravou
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

    bloquearCampos();
}


document.addEventListener("DOMContentLoaded", function () {

    campo("form-notificacoes").addEventListener("submit", function (event) {
        event.preventDefault();
        salvarAlteracoes();
    });

    campo("btn-cancelar-notificacoes").addEventListener("click", cancelarAlteracoes);

    carregarPreferencias();
});
