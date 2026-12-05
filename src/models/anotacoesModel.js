const bd = require("../database/config");

async function listar(idUsuario, idEmpresa) {
  const instrucao = `
    SELECT a.id, a.titulo, a.texto, a.id_ticket, t.ticker,
           a.dt_criacao, a.dt_atualizacao
    FROM anotacao AS a
    LEFT JOIN tickets AS t ON t.id = a.id_ticket
    WHERE a.id_usuario = ? AND a.id_empresa = ?
    ORDER BY a.dt_atualizacao DESC, a.id DESC;
  `;
  return await bd.executar(instrucao, [idUsuario, idEmpresa]);
}

async function existe(id, idUsuario, idEmpresa) {
  const instrucao = `
    SELECT id FROM anotacao
    WHERE id = ? AND id_usuario = ? AND id_empresa = ?;
  `;
  const resultado = await bd.executar(instrucao, [id, idUsuario, idEmpresa]);
  return resultado.length > 0;
}

async function ativoPertenceAEmpresa(idTicket, idEmpresa) {
  const instrucao = `
    SELECT id FROM carteira WHERE idEmpresa = ? AND idTicket = ? LIMIT 1;
  `;
  const resultado = await bd.executar(instrucao, [idEmpresa, idTicket]);
  return resultado.length > 0;
}

async function criar({ idUsuario, idEmpresa, idTicket, titulo, texto }) {
  const instrucao = `
    INSERT INTO anotacao (id_usuario, id_empresa, id_ticket, titulo, texto)
    VALUES (?, ?, ?, ?, ?);
  `;
  const resultado = await bd.executar(instrucao, [
    idUsuario,
    idEmpresa,
    idTicket,
    titulo,
    texto,
  ]);
  return resultado.insertId;
}

async function atualizar(
  id,
  idUsuario,
  idEmpresa,
  { idTicket, titulo, texto },
) {
  const instrucao = `
    UPDATE anotacao
    SET id_ticket = ?, titulo = ?, texto = ?, dt_atualizacao = NOW()
    WHERE id = ? AND id_usuario = ? AND id_empresa = ?;
  `;
  return await bd.executar(instrucao, [
    idTicket,
    titulo,
    texto,
    id,
    idUsuario,
    idEmpresa,
  ]);
}

async function deletar(id, idUsuario, idEmpresa) {
  const instrucao = `
    DELETE FROM anotacao
    WHERE id = ? AND id_usuario = ? AND id_empresa = ?;
  `;
  const resultado = await bd.executar(instrucao, [id, idUsuario, idEmpresa]);
  return resultado.affectedRows > 0;
}

module.exports = {
  listar,
  existe,
  ativoPertenceAEmpresa,
  criar,
  atualizar,
  deletar,
};
