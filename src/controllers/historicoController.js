const historicoModel = require("../models/historicoModel");

function listar(req, res) {
    const idUsuario = req.usuario.id;

    historicoModel.listar(idUsuario)
        .then(function (resultado) {
            res.status(200).json(resultado);
        })
        .catch(function (erro) {
            console.log(erro);
            res.status(500).json({ erro: "Erro ao buscar histórico" });
        });
}

function registrar(req, res) {
    const idUsuario = req.usuario.id;
    const { nomeArquivo, tamanhoArquivo } = req.body;

    if (!nomeArquivo || !tamanhoArquivo) {
        return res.status(400).json({ erro: "Dados incompletos" });
    }

    historicoModel.registrar(idUsuario, nomeArquivo, tamanhoArquivo)
        .then(function (resultado) {
            res.status(201).json(resultado);
        })
        .catch(function (erro) {
            console.log(erro);
            res.status(500).json({ erro: "Erro ao salvar arquivo" });
        });
}

function deletar(req, res) {
    const idUsuario = req.usuario.id;
    const idArquivo = req.params.id;

    historicoModel.deletar(idArquivo, idUsuario)
        .then(function (resultado) {
            res.status(200).json(resultado);
        })
        .catch(function (erro) {
            console.log(erro);
            res.status(500).json({ erro: "Erro ao deletar arquivo" });
        });
}

module.exports = {
    listar,
    registrar,
    deletar
};
