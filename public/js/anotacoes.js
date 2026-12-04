const LIMITE_TITULO = 100;
const LIMITE_TEXTO = 2000;
const LIMITE_RESUMO = 240;

let listaAnotacoes = [];
let salvando = false;

async function requisitar(url, opcoes = {}) {
  const resposta = await fetch(url, {
    ...opcoes,
    headers: {
      "Content-Type": "application/json",
      ...(opcoes.headers || {}),
    },
  });

  if (resposta.status === 401) {
    window.location.href = "autenticacao.html";
    return { ok: false, status: 401, dados: {} };
  }

  const dados = await resposta.json().catch(() => ({}));

  return {
    ok: resposta.ok,
    status: resposta.status,
    dados: dados,
  };
}

function criarElemento(tag, classe, texto) {
  const elemento = document.createElement(tag);

  elemento.className = classe;
  elemento.textContent = texto || "";

  return elemento;
}

function formatarDataHora(valor) {
  const data = new Date(valor);

  if (isNaN(data.getTime())) {
    return "";
  }

  return data.toLocaleString("pt-BR", {
    dateStyle: "short",
    timeStyle: "short",
  });
}

function atualizarContadores() {
  const titulo = document.getElementById("anotacao-titulo").value.length;
  const texto = document.getElementById("anotacao-texto").value.length;

  const contadorTitulo = document.getElementById("contador-titulo");
  const contadorTexto = document.getElementById("contador-texto");

  contadorTitulo.textContent = titulo + "/" + LIMITE_TITULO;
  contadorTexto.textContent = texto + "/" + LIMITE_TEXTO;

  contadorTitulo.classList.toggle("no-limite", titulo >= 90);
  contadorTexto.classList.toggle("no-limite", texto >= 1800);
}

async function carregarAtivos() {
  const select = document.getElementById("anotacao-ativo");

  try {
    const resposta = await requisitar("/dashboard/carregar-filtro");

    if (resposta.ok && Array.isArray(resposta.dados.ticket)) {
      resposta.dados.ticket.forEach(function (ativo) {
        const opcao = document.createElement("option");

        opcao.value = ativo.idTicket;
        opcao.textContent = ativo.ticker;

        select.appendChild(opcao);
      });
    }
  } catch (erro) {
    console.error("Erro ao carregar ativos:", erro);
  }
}

async function listarAnotacoes() {
  try {
    const resposta = await requisitar("/anotacoes");

    if (resposta.ok) {
      listaAnotacoes = resposta.dados;
      aplicarBusca();
    } else {
      mostrarPopup(resposta.dados.erro || "Erro ao carregar anotações.", false);
    }
  } catch (erro) {
    console.error("Erro ao buscar anotações:", erro);
    mostrarPopup("Erro ao conectar com o servidor.", false);
  }
}

function aplicarBusca() {
  const busca = document
    .getElementById("campo-busca")
    .value.toLowerCase()
    .trim();

  const anotacoesFiltradas = listaAnotacoes.filter(function (anotacao) {
    return (
      anotacao.titulo.toLowerCase().includes(busca) ||
      anotacao.texto.toLowerCase().includes(busca) ||
      (anotacao.ticker || "").toLowerCase().includes(busca)
    );
  });

  renderizarLista(anotacoesFiltradas, busca);
}

function renderizarLista(anotacoes, busca) {
  const container = document.getElementById("lista-anotacoes");
  const contador = document.getElementById("contador-anotacoes");

  container.replaceChildren();
  contador.textContent =
    anotacoes.length + (anotacoes.length === 1 ? " anotação" : " anotações");

  if (anotacoes.length === 0) {
    let mensagem =
      "Você ainda não tem anotações. Clique em “+ Nova anotação” para começar.";

    if (busca) {
      mensagem = "Nenhuma anotação encontrada para essa busca.";
    }

    container.appendChild(
      criarElemento("div", "estado-vazio estado-vazio-anotacoes", mensagem),
    );

    return;
  }

  anotacoes.forEach(function (anotacao) {
    container.appendChild(criarCartao(anotacao));
  });
}

function criarCartao(anotacao) {
  const cartao = criarElemento("article", "cartao-anotacao");

  const cabecalho = criarElemento("div", "cabecalho-anotacao");
  cabecalho.appendChild(
    criarElemento("h3", "titulo-anotacao", anotacao.titulo),
  );

  if (anotacao.ticker) {
    cabecalho.appendChild(criarElemento("span", "selo-ativo", anotacao.ticker));
  }

  cartao.appendChild(cabecalho);

  const texto = criarElemento("p", "texto-anotacao", anotacao.texto);
  cartao.appendChild(texto);

  if (
    anotacao.texto.length > LIMITE_RESUMO ||
    anotacao.texto.split("\n").length > 5
  ) {
    texto.classList.add("resumido");

    const botaoTexto = criarElemento(
      "button",
      "btn-alternar-texto",
      "Ver tudo",
    );
    botaoTexto.type = "button";

    botaoTexto.addEventListener("click", function () {
      const resumido = texto.classList.toggle("resumido");

      botaoTexto.textContent = resumido ? "Ver tudo" : "Recolher";
      botaoTexto.setAttribute("aria-expanded", String(!resumido));
    });

    cartao.appendChild(botaoTexto);
  }

  const rodape = criarElemento("div", "rodape-anotacao");

  let data = "Criada em " + formatarDataHora(anotacao.dt_criacao);

  if (
    anotacao.dt_atualizacao &&
    anotacao.dt_atualizacao !== anotacao.dt_criacao
  ) {
    data = "Editada em " + formatarDataHora(anotacao.dt_atualizacao);
  }

  rodape.appendChild(criarElemento("span", "data-anotacao", data));

  const acoes = criarElemento("div", "bloco-acoes");

  const editar = criarElemento("button", "btn-editar-card", "Editar");
  editar.type = "button";

  editar.addEventListener("click", function () {
    abrirFormulario(anotacao);
  });

  const excluir = criarElemento("button", "btn-remover-card", "Excluir");
  excluir.type = "button";

  excluir.addEventListener("click", function () {
    removerAnotacao(anotacao.id);
  });

  acoes.appendChild(editar);
  acoes.appendChild(excluir);
  rodape.appendChild(acoes);

  cartao.appendChild(rodape);

  return cartao;
}

function abrirFormulario(anotacao) {
  const formulario = document.getElementById("form-anotacao");

  formulario.reset();

  if (anotacao) {
    document.getElementById("anotacao-id").value = anotacao.id;
    document.getElementById("anotacao-titulo").value = anotacao.titulo;
    document.getElementById("anotacao-texto").value = anotacao.texto;
    document.getElementById("anotacao-ativo").value = anotacao.id_ticket || "";

    document.getElementById("titulo-painel-anotacao").textContent =
      "Editar anotação";
  } else {
    document.getElementById("anotacao-id").value = "";
    document.getElementById("titulo-painel-anotacao").textContent =
      "Nova anotação";
  }

  atualizarContadores();

  const painel = document.getElementById("painel-anotacao");

  painel.style.display = "block";
  painel.scrollIntoView({ behavior: "smooth", block: "start" });

  document.getElementById("anotacao-titulo").focus();
}

function fecharFormulario() {
  document.getElementById("painel-anotacao").style.display = "none";
  document.getElementById("form-anotacao").reset();
  document.getElementById("anotacao-id").value = "";

  atualizarContadores();
}

async function salvarAnotacao() {
  if (salvando) {
    return;
  }

  const id = document.getElementById("anotacao-id").value;
  const titulo = document.getElementById("anotacao-titulo").value.trim();
  const texto = document.getElementById("anotacao-texto").value.trim();
  const idTicket = document.getElementById("anotacao-ativo").value;

  if (!titulo) {
    mostrarPopup("Informe um título para a anotação.", false);
    return;
  }

  if (!texto) {
    mostrarPopup("Escreva o conteúdo da anotação.", false);
    return;
  }

  const botao = document.getElementById("btn-salvar-anotacao");

  salvando = true;
  botao.disabled = true;

  try {
    let url = "/anotacoes";
    let metodo = "POST";

    if (id) {
      url = "/anotacoes/" + id;
      metodo = "PUT";
    }

    const resposta = await requisitar(url, {
      method: metodo,
      body: JSON.stringify({
        titulo: titulo,
        texto: texto,
        idTicket: idTicket || null,
      }),
    });

    if (resposta.ok) {
      let mensagem = "Anotação criada com sucesso!";

      if (id) {
        mensagem = "Anotação atualizada com sucesso!";
      }

      mostrarPopup(mensagem, true);

      fecharFormulario();
      await listarAnotacoes();
    } else if (resposta.status !== 401) {
      mostrarPopup(resposta.dados.erro || "Erro ao salvar a anotação.", false);
    }
  } catch (erro) {
    console.error("Erro ao salvar anotação:", erro);
    mostrarPopup("Erro ao conectar com o servidor.", false);
  } finally {
    salvando = false;
    botao.disabled = false;
  }
}

function removerAnotacao(id) {
  mostrarConfirmacao(
    "Excluir anotação",
    "Tem certeza que deseja excluir esta anotação? Esta ação não pode ser desfeita.",
    "Excluir",
    async function () {
      try {
        const resposta = await requisitar("/anotacoes/" + id, {
          method: "DELETE",
        });

        if (resposta.ok) {
          mostrarPopup("Anotação excluída com sucesso!", true);
          await listarAnotacoes();
        } else if (resposta.status !== 401) {
          mostrarPopup(
            resposta.dados.erro || "Erro ao excluir a anotação.",
            false,
          );
        }
      } catch (erro) {
        console.error("Erro ao excluir anotação:", erro);
        mostrarPopup("Erro ao conectar com o servidor.", false);
      }
    },
  );
}

document.addEventListener("DOMContentLoaded", function () {
  carregarUsuario();
  carregarAtivos();
  listarAnotacoes();

  document
    .getElementById("btn-nova-anotacao")
    .addEventListener("click", function () {
      abrirFormulario();
    });

  document
    .getElementById("btn-fechar-painel")
    .addEventListener("click", fecharFormulario);
  document
    .getElementById("btn-cancelar-anotacao")
    .addEventListener("click", fecharFormulario);

  document
    .getElementById("campo-busca")
    .addEventListener("input", aplicarBusca);

  document
    .getElementById("anotacao-titulo")
    .addEventListener("input", atualizarContadores);
  document
    .getElementById("anotacao-texto")
    .addEventListener("input", atualizarContadores);

  document
    .getElementById("form-anotacao")
    .addEventListener("submit", function (evento) {
      evento.preventDefault();
      salvarAnotacao();
    });
});
