let listaTickers = [
  {
    id: "CARTEIRA",
    nome: "Carteira Consolidada",
    busca: "carteira consolidada",
  },
];

const idsTickers = new Set(["CARTEIRA"]);
const LIMITE_SUGESTOES = 30;
let timerBusca = null;

function escaparHtml(texto) {
  return String(texto).replace(/[&<>"']/g, function (c) {
    return {
      "&": "&amp;",
      "<": "&lt;",
      ">": "&gt;",
      '"': "&quot;",
      "'": "&#39;",
    }[c];
  });
}

function buscarTicker() {
  clearTimeout(timerBusca);
  timerBusca = setTimeout(renderizarSugestoes, 120);
}

function renderizarSugestoes() {
  const termo = document
    .getElementById("campo-ticker")
    .value.trim()
    .toLowerCase();

  const lista = document.getElementById("lista-tickers");

  const comecaCom = [];
  const contem = [];
  let total = 0;

  for (const item of listaTickers) {
    const pos = item.busca.indexOf(termo);

    if (pos === -1) continue;

    total++;

    if (pos === 0) {
      if (comecaCom.length < LIMITE_SUGESTOES) {
        comecaCom.push(item);
      }
    } else if (contem.length < LIMITE_SUGESTOES) {
      contem.push(item);
    }
  }

  const itens = comecaCom.concat(contem).slice(0, LIMITE_SUGESTOES);

  let html = itens
    .map(function (item) {
      return `<div class="item-sugestao" data-id="${escaparHtml(item.id)}" data-nome="${escaparHtml(item.nome)}">${escaparHtml(item.nome)}</div>`;
    })
    .join("");

  if (itens.length === 0) {
    html = `<div class="item-sugestao sem-resultado">Nenhum ativo encontrado</div>`;
  } else if (total > itens.length) {
    html += `<div class="item-sugestao sem-resultado">Mostrando ${itens.length} de ${total}. Continue digitando para filtrar.</div>`;
  }

  lista.innerHTML = html;
  lista.style.display = "block";
}

document
  .getElementById("lista-tickers")
  .addEventListener("mousedown", function (e) {
    const item = e.target.closest(".item-sugestao[data-id]");

    if (item) {
      selecionarTicker(item.dataset.id, item.dataset.nome);
    }
  });

function selecionarTicker(id, nome) {
  document.getElementById("campo-ticker").value = nome;
  document.getElementById("ticker").value = id;
  document.getElementById("lista-tickers").style.display = "none";

  carregarDadosGraficos();
}

function fecharLista() {
  document.getElementById("lista-tickers").style.display = "none";
}

async function carregarDadosGraficos() {
  try {
    const idTicket = document.getElementById("ticker").value;

    const res = await fetch(
      "/dashboard/carregar-graficos?idTicket=" + encodeURIComponent(idTicket),
    );

    if (!res.ok) {
      throw new Error("Não foi possível carregar os dados dos gráficos.");
    }

    const dados = await res.json();

    const cotacoes = dados.cotacoes || [];
    const ibov = dados.ibov || [];

    calcularEAtualizarKPIs(cotacoes);
    atualizarGraficos(cotacoes, ibov);
  } catch (erro) {
    console.log("Erro ao buscar cotacoes:", erro);
  }
}

async function carregarFiltro() {
  try {
    const res = await fetch("/dashboard/carregar-filtro");
    const dados = await res.json();

    userName.innerHTML = `${dados.usuario.nome}`;

    const primeiraLetra = dados.usuario.nome[0];

    avatarUsuario.innerHTML = `${primeiraLetra.toUpperCase()}`;
    nomeUsuario.innerHTML = `${dados.usuario.nome}`;

    const itensBanco = dados.ticker || dados.ticket || [];

    itensBanco.forEach((item) => {
      const id = item.idTicket || item.idTicker || item.id || item.ticker;
      const codigo = item.ticker || id;

      if (id && !idsTickers.has(String(id))) {
        idsTickers.add(String(id));

        const nome = codigo ? `${codigo} - Ativo` : `Ativo #${id}`;

        listaTickers.push({
          id: String(id),
          nome: nome,
          busca: nome.toLowerCase(),
        });
      }
    });

    const [carteira, ...resto] = listaTickers;

    resto.sort((a, b) => a.nome.localeCompare(b.nome));

    listaTickers = [carteira, ...resto];
  } catch (erro) {
    console.log("Erro ao carregar filtro:", erro);
  }
}

async function carregarTela() {
  await carregarFiltro();
  await carregarDadosGraficos();

  alternarIbov();

  document
    .getElementById("ticker")
    ?.addEventListener("change", carregarDadosGraficos);
}

const ctxVolume = document
  .getElementById("grafVolumeFinanceiro")
  .getContext("2d");

const grafVolumeFinanceiro = new Chart(ctxVolume, {
  data: {
    labels: [],
    datasets: [
      {
        type: "bar",
        label: "Volume Financeiro (R$ mi)",
        data: [],
        backgroundColor: "rgba(6, 182, 212, 0.55)",
        borderColor: "rgba(6, 182, 212, 1)",
        borderWidth: 1.5,
        borderRadius: 3,
        yAxisID: "yVolume",
        order: 2,
      },
      {
        type: "line",
        label: "Preço do Ativo (R$)",
        data: [],
        backgroundColor: "rgba(22, 101, 52, 0.15)",
        borderColor: "rgba(22, 101, 52, 1)",
        borderWidth: 3,
        tension: 0.2,
        pointRadius: 0,
        pointHoverRadius: 5,
        pointBackgroundColor: "rgba(22, 101, 52, 1)",
        yAxisID: "yPreco",
        order: 1,
      },
    ],
  },

  options: {
    responsive: true,
    maintainAspectRatio: false,

    interaction: {
      mode: "index",
      intersect: false,
    },

    plugins: {
      legend: {
        position: "top",
      },

      tooltip: {
        callbacks: {
          label: function (context) {
            if (context.dataset.yAxisID === "yVolume") {
              return `Volume estimado: R$ ${context.parsed.y.toLocaleString("pt-BR")} mi`;
            }

            if (context.dataset.label.includes("Índice")) {
              return `Índice: ${context.parsed.y.toFixed(2)}`;
            }

            return `Preço: R$ ${context.parsed.y.toLocaleString("pt-BR", {
              minimumFractionDigits: 2,
            })}`;
          },
        },
      },
    },

    scales: {
      x: {
        grid: {
          display: false,
        },
        ticks: {
          maxTicksLimit: 12,
          maxRotation: 0,
        },
      },

      yVolume: {
        type: "linear",
        position: "left",
        beginAtZero: true,

        title: {
          display: true,
          text: "Volume (R$ mi)",
        },

        ticks: {
          callback: function (val) {
            return "R$ " + val + " mi";
          },
        },
      },

      yPreco: {
        type: "linear",
        position: "right",

        grid: {
          drawOnChartArea: false,
        },

        title: {
          display: true,
          text: "Preço (R$)",
        },

        ticks: {
          callback: function (val) {
            return "R$ " + val.toFixed(2);
          },
        },
      },
    },
  },
});

const ctx = document.getElementById("grafRentabilidade").getContext("2d");

const grafRentabilidade = new Chart(ctx, {
  type: "line",

  data: {
    labels: [],

    datasets: [
      {
        label: "Rentabilidade",
        data: [],
        backgroundColor: "rgba(54, 162, 235, 0.1)",
        borderColor: "rgba(54, 162, 235, 1)",
        borderWidth: 2.5,
        tension: 0.2,
        fill: true,
        pointRadius: 0,
        pointHoverRadius: 4,
        pointBackgroundColor: "rgba(54, 162, 235, 1)",
      },
      {
        label: "Benchmark (Ibovespa ^BVSP)",
        data: [],
        borderColor: "rgba(245, 158, 11, 1)",
        backgroundColor: "transparent",
        borderWidth: 2,
        borderDash: [5, 4],
        tension: 0.2,
        pointRadius: 0,
        pointHoverRadius: 4,
        hidden: true,
      },
    ],
  },

  options: {
    responsive: true,
    maintainAspectRatio: false,

    interaction: {
      mode: "index",
      intersect: false,
    },

    plugins: {
      legend: {
        position: "top",
      },

      tooltip: {
        callbacks: {
          label: function (context) {
            const valor = context.parsed.y;

            if (valor === null || !Number.isFinite(valor)) {
              return `${context.dataset.label}: sem dados`;
            }

            const escala = document.getElementById("escalaGrafico").value;
            const ehCarteira =
              document.getElementById("ticker").value === "CARTEIRA";
            const ehIbov = context.datasetIndex === 1;

            if (escala === "VALOR_NOMINAL") {
              if (ehIbov) {
                return `Ibovespa: ${valor.toLocaleString("pt-BR", {
                  minimumFractionDigits: 2,
                  maximumFractionDigits: 2,
                })} pts`;
              }

              if (ehCarteira) {
                return `Índice da Carteira: ${valor.toFixed(2)}`;
              }

              return `Preço: ${valor.toLocaleString("pt-BR", {
                style: "currency",
                currency: "BRL",
              })}`;
            }

            return `${context.dataset.label}: ${valor.toFixed(2)}%`;
          },
        },
      },
    },

    scales: {
      x: {
        grid: {
          display: false,
        },

        ticks: {
          maxTicksLimit: 12,
          maxRotation: 0,
        },
      },

      y: {
        ticks: {
          callback: function (value) {
            return value + "%";
          },
        },
      },
    },
  },
});

let dadosPercentualIbov = [];
let dadosNominalIbov = [];

let dadosNominalCarteira = [];
let dadosPercentualCarteira = [];

function alternarIbov() {
  const benchmarkSelect = document.getElementById("benchmark");
  const escala = document.getElementById("escalaGrafico");

  const exibir =
    benchmarkSelect &&
    benchmarkSelect.value === "IBOV" &&
    escala &&
    escala.value !== "VALOR_NOMINAL";

  if (grafRentabilidade) {
    grafRentabilidade.setDatasetVisibility(1, exibir);
    grafRentabilidade.data.datasets[1].hidden = !exibir;
    grafRentabilidade.update();
  }
}

function alternarEscala() {
  const escala = document.getElementById("escalaGrafico").value;
  const ehCarteira = document.getElementById("ticker").value === "CARTEIRA";

  if (escala === "VALOR_NOMINAL") {
    grafRentabilidade.data.datasets[0].data = dadosNominalCarteira;

    if (grafRentabilidade.data.datasets[1]) {
      grafRentabilidade.data.datasets[1].data = dadosNominalIbov;
    }

    grafRentabilidade.options.scales.y.ticks.callback = function (valor) {
      return ehCarteira
        ? Number(valor).toFixed(2)
        : "R$ " + Number(valor).toFixed(2);
    };

    grafRentabilidade.options.scales.y.title = {
      display: true,
      text: ehCarteira ? "Índice da Carteira" : "Preço (R$)",
    };
  } else {
    grafRentabilidade.data.datasets[0].data = dadosPercentualCarteira;

    if (grafRentabilidade.data.datasets[1]) {
      grafRentabilidade.data.datasets[1].data = dadosPercentualIbov;
    }

    grafRentabilidade.options.scales.y.ticks.callback = function (valor) {
      return valor + "%";
    };

    grafRentabilidade.options.scales.y.title = {
      display: true,
      text: "Rentabilidade (%)",
    };
  }

  alternarIbov();
  grafRentabilidade.update();
}

function formatarData(valorData) {
  if (!valorData) return "";

  const d = new Date(valorData);

  const dia = String(d.getUTCDate()).padStart(2, "0");
  const mes = String(d.getUTCMonth() + 1).padStart(2, "0");

  return `${dia}/${mes}`;
}

function agruparPorTicker(cotacoes) {
  const ativos = new Map();

  for (let i = 0; i < cotacoes.length; i++) {
    const cotacao = cotacoes[i];

    const ticker = cotacao.ticker;
    const preco = Number(cotacao.preco_adj_close);

    if (!ticker || preco <= 0 || !Number.isFinite(preco)) {
      continue;
    }

    if (!ativos.has(ticker)) {
      ativos.set(ticker, []);
    }

    ativos.get(ticker).push(cotacao);
  }

  for (const [ticker, lista] of ativos) {
    lista.sort(function (a, b) {
      return obterData(a).localeCompare(obterData(b));
    });
  }

  return ativos;
}

function obterData(cotacao) {
  const valor = cotacao.data_fechamento;

  if (!valor) return "";

  if (valor instanceof Date) {
    return valor.toISOString().substring(0, 10);
  }

  const texto = String(valor).trim();

  const dataISO = texto.match(/^(\d{4}-\d{2}-\d{2})/);

  if (dataISO) {
    return dataISO[1];
  }

  const data = new Date(valor);

  if (Number.isNaN(data.getTime())) {
    return "";
  }

  return data.toISOString().substring(0, 10);
}

function obterNumeroValido(valor) {
  if (valor === null || valor === undefined || String(valor).trim() === "") {
    return null;
  }

  const numero = Number(valor);

  if (!Number.isFinite(numero)) {
    return null;
  }

  return numero;
}

function calcularRetornos(cotacoes) {
  const retornos = [];

  for (let i = 1; i < cotacoes.length; i++) {
    const anterior = Number(cotacoes[i - 1].preco_adj_close);
    const atual = Number(cotacoes[i].preco_adj_close);

    if (anterior > 0 && atual > 0) {
      retornos.push({
        data: obterData(cotacoes[i]),
        valor: (atual - anterior) / anterior,
      });
    }
  }

  return retornos;
}

function calcularVolatilidade(retornos) {
  if (retornos.length < 2) {
    return null;
  }

  let soma = 0;

  for (let i = 0; i < retornos.length; i++) {
    soma += retornos[i].valor;
  }

  const media = soma / retornos.length;

  let somaDesvios = 0;

  for (let i = 0; i < retornos.length; i++) {
    const diferenca = retornos[i].valor - media;

    somaDesvios += diferenca * diferenca;
  }

  const desvioPadrao = Math.sqrt(somaDesvios / (retornos.length - 1));

  return desvioPadrao * Math.sqrt(252) * 100;
}

function calcularDrawdown(precos) {
  let maiorPreco = 0;
  let maiorQueda = 0;

  for (let i = 0; i < precos.length; i++) {
    const preco = obterNumeroValido(precos[i]);

    if (preco === null || preco <= 0) {
      continue;
    }

    if (preco > maiorPreco) {
      maiorPreco = preco;
    }

    if (maiorPreco > 0) {
      const queda = ((preco - maiorPreco) / maiorPreco) * 100;

      if (queda < maiorQueda) {
        maiorQueda = queda;
      }
    }
  }

  return maiorQueda;
}

function montarSerieCarteira(ativos) {
  const retornosPorData = new Map();
  const datas = new Set();

  for (const [ticker, cotacoes] of ativos) {
    for (let i = 0; i < cotacoes.length; i++) {
      datas.add(obterData(cotacoes[i]));
    }

    const retornos = calcularRetornos(cotacoes);

    for (let i = 0; i < retornos.length; i++) {
      const retorno = retornos[i];

      if (!retornosPorData.has(retorno.data)) {
        retornosPorData.set(retorno.data, []);
      }

      retornosPorData.get(retorno.data).push(retorno.valor);
    }
  }

  const datasOrdenadas = Array.from(datas).sort();

  const indice = [];
  const retornosCarteira = [];

  let valorIndice = 100;

  for (let i = 0; i < datasOrdenadas.length; i++) {
    const data = datasOrdenadas[i];

    const retornosDoDia = retornosPorData.get(data);

    if (retornosDoDia && retornosDoDia.length > 0) {
      let soma = 0;

      for (let j = 0; j < retornosDoDia.length; j++) {
        soma += retornosDoDia[j];
      }

      const retornoMedio = soma / retornosDoDia.length;

      valorIndice = valorIndice * (1 + retornoMedio);

      retornosCarteira.push({
        data: data,
        valor: retornoMedio,
      });
    }

    indice.push(valorIndice);
  }

  return {
    datas: datasOrdenadas,
    indice: indice,
    retornos: retornosCarteira,
  };
}

function atualizarGraficos(cotacoes, cotacoesIbov) {
  const temCotacoes = cotacoes && cotacoes.length > 0;
  const temIbov = cotacoesIbov && cotacoesIbov.length > 0;

  if (!temCotacoes) {
    grafRentabilidade.data.labels = [];
    grafRentabilidade.data.datasets[0].data = [];
    grafRentabilidade.data.datasets[1].data = [];

    grafVolumeFinanceiro.data.labels = [];
    grafVolumeFinanceiro.data.datasets[0].data = [];
    grafVolumeFinanceiro.data.datasets[1].data = [];

    grafRentabilidade.update();
    grafVolumeFinanceiro.update();

    return;
  }

  const ativos = agruparPorTicker(cotacoes);

  const idSelecionado = document.getElementById("ticker").value;

  const ehCarteira = idSelecionado === "CARTEIRA";

  let datas = [];
  let dadosNominal = [];
  let dadosPercentual = [];

  if (ehCarteira) {
    const serie = montarSerieCarteira(ativos);

    datas = serie.datas;
    dadosNominal = serie.indice;

    for (let i = 0; i < serie.indice.length; i++) {
      dadosPercentual.push((serie.indice[i] / 100 - 1) * 100);
    }

    grafVolumeFinanceiro.data.datasets[1].label =
      "Índice da Carteira (base 100)";
  } else {
    const lista = Array.from(ativos.values())[0] || [];

    for (let i = 0; i < lista.length; i++) {
      const preco = Number(lista[i].preco_adj_close);

      datas.push(obterData(lista[i]));
      dadosNominal.push(preco);
    }

    const precoInicial = dadosNominal[0];

    for (let i = 0; i < dadosNominal.length; i++) {
      dadosPercentual.push(
        ((dadosNominal[i] - precoInicial) / precoInicial) * 100,
      );
    }

    grafVolumeFinanceiro.data.datasets[1].label = "Preço do Ativo (R$)";
  }

  dadosNominalCarteira = dadosNominal;
  dadosPercentualCarteira = dadosPercentual;

  const ibovPorData = new Map();

  if (temIbov) {
    for (let i = 0; i < cotacoesIbov.length; i++) {
      const preco = obterNumeroValido(cotacoesIbov[i].preco_adj_close);
      const data = obterData(cotacoesIbov[i]);

      if (preco !== null && preco > 0 && data) {
        ibovPorData.set(data, preco);
      }
    }
  }

  const precosIbov = [];

  let primeiroPrecoIbov = null;

  for (let i = 0; i < datas.length; i++) {
    const preco = ibovPorData.get(datas[i]);

    if (preco !== undefined && primeiroPrecoIbov === null) {
      primeiroPrecoIbov = preco;
    }

    precosIbov.push(preco !== undefined ? preco : null);
  }

  dadosNominalIbov = precosIbov;
  dadosPercentualIbov = [];

  for (let i = 0; i < precosIbov.length; i++) {
    if (precosIbov[i] === null || primeiroPrecoIbov === null) {
      dadosPercentualIbov.push(null);
    } else {
      dadosPercentualIbov.push(
        ((precosIbov[i] - primeiroPrecoIbov) / primeiroPrecoIbov) * 100,
      );
    }
  }

  grafRentabilidade.data.labels = datas;

  grafRentabilidade.data.datasets[0].label = ehCarteira
    ? "Rentabilidade da Carteira"
    : "Rentabilidade do Ativo";

  grafRentabilidade.data.datasets[0].data = dadosPercentual;

  grafRentabilidade.data.datasets[1].data = dadosPercentualIbov;

  grafVolumeFinanceiro.data.labels = datas;

  const volumesEstimados = [];

  for (let i = 0; i < datas.length; i++) {
    const precoAtual = dadosNominal[i];

    const precoAnterior = i > 0 ? dadosNominal[i - 1] : precoAtual;

    const oscilacao = Math.abs(precoAtual - precoAnterior);

    const oscilacaoPerc = precoAtual > 0 ? oscilacao / precoAtual : 0.02;

    const volumeBase = Math.max(90, precoAtual * 4.5);

    const oscilacaoFator = 1 + oscilacaoPerc * 5;

    const variacaoDia = (((i * 13 + 7) % 29) - 14) / 100;

    const volumeEstimado = Number(
      (volumeBase * oscilacaoFator * (1 + variacaoDia)).toFixed(1),
    );

    volumesEstimados.push(volumeEstimado);
  }

  grafVolumeFinanceiro.data.datasets[0].data = volumesEstimados;

  grafVolumeFinanceiro.data.datasets[1].data = dadosNominal;

  grafVolumeFinanceiro.data.datasets[0].hidden = false;

  grafVolumeFinanceiro.options.scales.yVolume.display = true;

  grafVolumeFinanceiro.options.scales.yPreco.title.text = ehCarteira
    ? "Índice da Carteira"
    : "Preço (R$)";

  grafVolumeFinanceiro.update();

  alternarEscala();
}

function calcularEAtualizarKPIs(cotacoes) {
  const maiorRisco = document.querySelector(
    '[data-kpi="maior-risco"] [data-field="value"]',
  );

  const maiorRiscoDelta = document.querySelector(
    '[data-kpi="maior-risco"] [data-field="delta"]',
  );

  const menorRisco = document.querySelector(
    '[data-kpi="menor-risco"] [data-field="value"]',
  );

  const menorRiscoDelta = document.querySelector(
    '[data-kpi="menor-risco"] [data-field="delta"]',
  );

  const tituloMaior = document.querySelector(
    '[data-kpi="maior-risco"] .titulo-indicador',
  );

  const tituloMenor = document.querySelector(
    '[data-kpi="menor-risco"] .titulo-indicador',
  );

  const volatilidadeValor = document.querySelector(
    '[data-kpi="volatilidade-media"] [data-field="value"]',
  );

  const volatilidadeDelta = document.querySelector(
    '[data-kpi="volatilidade-media"] [data-field="delta"]',
  );

  const drawdownValor = document.querySelector(
    '[data-kpi="drawdown-maximo"] [data-field="value"]',
  );

  const drawdownDelta = document.querySelector(
    '[data-kpi="drawdown-maximo"] [data-field="delta"]',
  );

  const idSelecionado = document.getElementById("ticker").value;
  const ehCarteira = idSelecionado === "CARTEIRA";

  if (ehCarteira) {
    tituloMaior.textContent = "Maior risco";
    tituloMenor.textContent = "Menor risco";
  } else {
    tituloMaior.textContent = "Maior valor";
    tituloMenor.textContent = "Menor valor";
  }

  if (!cotacoes || cotacoes.length === 0) {
    maiorRisco.textContent = "--";
    maiorRiscoDelta.textContent = "Sem dados";

    menorRisco.textContent = "--";
    menorRiscoDelta.textContent = "Sem dados";

    volatilidadeValor.textContent = "--";
    volatilidadeDelta.textContent = "Sem dados";

    drawdownValor.textContent = "--";
    drawdownDelta.textContent = "Sem dados";

    return;
  }

  const ativos = agruparPorTicker(cotacoes);

  const riscos = [];

  for (const [ticker, lista] of ativos) {
    const retornos = calcularRetornos(lista);

    const volatilidade = calcularVolatilidade(retornos);

    if (volatilidade !== null && Number.isFinite(volatilidade)) {
      riscos.push({
        ticker: ticker,
        volatilidade: volatilidade,
      });
    }
  }

  let retornosPrincipais = [];
  let precosPrincipais = [];

  if (ehCarteira) {
    const serie = montarSerieCarteira(ativos);

    retornosPrincipais = serie.retornos;
    precosPrincipais = serie.indice;
  } else {
    const lista = Array.from(ativos.values())[0] || [];

    retornosPrincipais = calcularRetornos(lista);

    let maiorValor = null;
    let menorValor = null;

    for (let i = 0; i < lista.length; i++) {
      const maximo = obterNumeroValido(lista[i].preco_max);
      const minimo = obterNumeroValido(lista[i].preco_min);

      if (
        maximo !== null &&
        maximo > 0 &&
        (maiorValor === null || maximo > maiorValor)
      ) {
        maiorValor = maximo;
      }

      if (
        minimo !== null &&
        minimo > 0 &&
        (menorValor === null || minimo < menorValor)
      ) {
        menorValor = minimo;
      }

      precosPrincipais.push(Number(lista[i].preco_adj_close));
    }

    maiorRisco.textContent =
      maiorValor === null
        ? "--"
        : maiorValor.toLocaleString("pt-BR", {
            style: "currency",
            currency: "BRL",
          });

    maiorRiscoDelta.textContent =
      maiorValor === null ? "Dados insuficientes" : "Maior cotação no período";

    menorRisco.textContent =
      menorValor === null
        ? "--"
        : menorValor.toLocaleString("pt-BR", {
            style: "currency",
            currency: "BRL",
          });

    menorRiscoDelta.textContent =
      menorValor === null ? "Dados insuficientes" : "Menor cotação no período";
  }

  const volatilidade = calcularVolatilidade(retornosPrincipais);

  const drawdown = calcularDrawdown(precosPrincipais);

  if (ehCarteira) {
    let maior = null;
    let menor = null;

    for (let i = 0; i < riscos.length; i++) {
      const risco = riscos[i];

      if (maior === null || risco.volatilidade > maior.volatilidade) {
        maior = risco;
      }

      if (menor === null || risco.volatilidade < menor.volatilidade) {
        menor = risco;
      }
    }

    maiorRisco.textContent = maior ? maior.ticker : "--";

    maiorRiscoDelta.textContent = maior
      ? "Volatilidade: " + maior.volatilidade.toFixed(2) + "%"
      : "Dados insuficientes";

    menorRisco.textContent = menor ? menor.ticker : "--";

    menorRiscoDelta.textContent = menor
      ? "Volatilidade: " + menor.volatilidade.toFixed(2) + "%"
      : "Dados insuficientes";
  }

  volatilidadeValor.textContent =
    volatilidade === null ? "--" : volatilidade.toFixed(2) + "%";

  volatilidadeDelta.textContent =
    volatilidade === null
      ? "Dados insuficientes"
      : ehCarteira
        ? "Carteira com pesos iguais"
        : "Volatilidade anualizada";

  drawdownValor.textContent =
    precosPrincipais.length > 0 ? drawdown.toFixed(2) + "%" : "--";

  drawdownDelta.textContent = "Maior queda em relação ao pico anterior";
}
