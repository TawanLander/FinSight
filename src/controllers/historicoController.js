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

async function deletar(req, res) {
  try {
    const id = Number.parseInt(req.params.id, 10);

    if (!Number.isInteger(id) || id <= 0) {
      return res
        .status(400)
        .json({ erro: "Identificador do arquivo inválido" });
    }

    const deletado = await historicoModel.deletar(id, req.usuario.id);

    if (!deletado) {
      return res
        .status(404)
        .json({ erro: "Arquivo não encontrado no histórico" });
    }

    return res
      .status(200)
      .json({ mensagem: "Arquivo excluído do histórico com sucesso" });
  } catch (erro) {
    console.error(erro);
    return res
      .status(500)
      .json({ erro: "Erro ao excluir o arquivo do histórico" });
  }
}

module.exports = {
    listar,
    registrar,
    deletar
};
