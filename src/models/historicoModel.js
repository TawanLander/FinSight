const bd = require("../database/config");

function listar(idUsuario) {
    const instrucao = `
        SELECT
            id,
            nome_arquivo,
            tamanho_arquivo,
            data_hora_envio
        FROM historico_upload
        WHERE id_usuario = ?
        ORDER BY data_hora_envio DESC;
    `;
    return bd.executar(instrucao, [idUsuario]);
}

function registrar(idUsuario, nomeArquivo, tamanhoArquivo) {
    const instrucao = `
        INSERT INTO historico_upload (
            id_usuario,
            nome_arquivo,
            tamanho_arquivo,
            data_hora_envio,
            status_processamento
        ) VALUES (?, ?, ?, NOW(), 'Processado');
    `;
    return bd.executar(instrucao, [idUsuario, nomeArquivo, tamanhoArquivo]);
}

function deletar(idArquivo, idUsuario) {
    const instrucao = `
        DELETE FROM historico_upload WHERE id = ? AND id_usuario = ?;
    `;
    return bd.executar(instrucao, [idArquivo, idUsuario]);
}

async function deletar(id, idUsuario) {
    const instrucao = `
        DELETE FROM historico_upload
        WHERE id = ? AND id_usuario = ?;
    `;

    const resultado = await bd.executar(instrucao, [id, idUsuario]);
    return resultado.affectedRows > 0;
}

module.exports = {
    listar,
    registrar,
    deletar
};
