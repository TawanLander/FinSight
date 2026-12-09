const bd = require("../database/config");

async function carregar(idEmpresa) {
  const instrucao = `
    SELECT c.*, t.ticker
    FROM carteira AS c
    JOIN tickets AS t ON c.idTicket = t.id
    WHERE c.idEmpresa = ?;
  `;

  return await bd.executar(instrucao, [idEmpresa]);
}

async function buscarCotacoes(idEmpresa, idTicket = null) {
  let instrucao = "";
  const parametros = [idEmpresa];

  if (idTicket && idTicket !== "CARTEIRA") {
    instrucao = `
      SELECT
        t.id AS idTicket,
        t.ticker,
        ch.data_fechamento,
        ch.preco_adj_close,
        ch.preco_max,
        ch.preco_min
      FROM carteira c
      JOIN tickets t ON c.idTicket = t.id
      JOIN cotacao_historico ch ON ch.id_tickets = t.id
      WHERE c.idEmpresa = ?
        AND ch.id_tickets = ?
      ORDER BY ch.data_fechamento ASC;
    `;

    parametros.push(idTicket);
  } else {
    instrucao = `
      SELECT
        t.id AS idTicket,
        t.ticker,
        ch.data_fechamento,
        ch.preco_adj_close,
        ch.preco_max,
        ch.preco_min
      FROM carteira c
      JOIN tickets t ON c.idTicket = t.id
      JOIN cotacao_historico ch ON ch.id_tickets = t.id
      WHERE c.idEmpresa = ?
      ORDER BY ch.data_fechamento ASC, t.ticker ASC;
    `;
  }

  return await bd.executar(instrucao, parametros);
}

async function buscarCotacoesIbov() {
  const instrucao = `
    SELECT
      t.ticker,
      ch.data_fechamento,
      ch.preco_adj_close
    FROM tickets t
    JOIN cotacao_historico ch ON ch.id_tickets = t.id
    WHERE t.ticker = 'IBOV'
    ORDER BY ch.data_fechamento ASC;
  `;

  return await bd.executar(instrucao);
}

module.exports = {
  carregar,
  buscarCotacoes,
  buscarCotacoesIbov,
};
