const anotacoesModel = require("../models/anotacoesModel");

const TITULO_MAX = 100;
const TEXTO_MAX = 2000;

function identificar(req) {
  const usuario = req.usuario || {};

  return {
    idUsuario: usuario.id,
    idEmpresa: usuario.id_empresa ?? usuario.enterprise_id,
  };
}

function lerId(valor) {
  const numero = Number(valor);

  if (Number.isInteger(numero) && numero > 0) {
    return numero;
  }

  return null;
}

function validarCorpo(corpo) {
  corpo = corpo || {};

  const titulo = typeof corpo.titulo === "string" ? corpo.titulo.trim() : "";
  const texto = typeof corpo.texto === "string" ? corpo.texto.trim() : "";

  if (!titulo) {
    return { erro: "Informe um título para a anotação." };
  }

  if (titulo.length > TITULO_MAX) {
    return { erro: "O título deve ter no máximo 100 caracteres." };
  }

  if (!texto) {
    return { erro: "Escreva o conteúdo da anotação." };
  }

  if (texto.length > TEXTO_MAX) {
    return { erro: "O texto deve ter no máximo 2000 caracteres." };
  }

  let idTicket = null;

  if (
    corpo.idTicket !== undefined &&
    corpo.idTicket !== null &&
    corpo.idTicket !== ""
  ) {
    idTicket = lerId(corpo.idTicket);

    if (!idTicket) {
      return { erro: "Ativo inválido." };
    }
  }

  return {
    dados: {
      titulo,
      texto,
      idTicket,
    },
  };
}

async function listar(req, res) {
  const { idUsuario, idEmpresa } = identificar(req);

  if (!idUsuario || !idEmpresa) {
    return res.status(400).json({
      erro: "Não foi possível identificar o usuário autenticado",
    });
  }

  try {
    const anotacoes = await anotacoesModel.listar(idUsuario, idEmpresa);

    return res.status(200).json(anotacoes);
  } catch (erro) {
    console.error("Erro ao listar anotações:", erro);

    return res.status(500).json({
      erro: "Erro ao listar anotações",
    });
  }
}

async function criar(req, res) {
  const { idUsuario, idEmpresa } = identificar(req);

  if (!idUsuario || !idEmpresa) {
    return res.status(400).json({
      erro: "Não foi possível identificar o usuário autenticado",
    });
  }

  const resultado = validarCorpo(req.body);

  if (resultado.erro) {
    return res.status(400).json({ erro: resultado.erro });
  }

  const dados = resultado.dados;

  try {
    if (dados.idTicket) {
      const pertence = await anotacoesModel.ativoPertenceAEmpresa(
        dados.idTicket,
        idEmpresa,
      );

      if (!pertence) {
        return res.status(400).json({
          erro: "Este ativo não está na carteira da sua empresa.",
        });
      }
    }

    const id = await anotacoesModel.criar({
      idUsuario,
      idEmpresa,
      ...dados,
    });

    return res.status(201).json({
      id,
      mensagem: "Anotação criada com sucesso!",
    });
  } catch (erro) {
    console.error("Erro ao criar anotação:", erro);

    return res.status(500).json({
      erro: "Erro ao criar anotação",
    });
  }
}

async function atualizar(req, res) {
  const { idUsuario, idEmpresa } = identificar(req);

  if (!idUsuario || !idEmpresa) {
    return res.status(400).json({
      erro: "Não foi possível identificar o usuário autenticado",
    });
  }

  const id = lerId(req.params.id);

  if (!id) {
    return res.status(400).json({ erro: "Anotação inválida." });
  }

  const resultado = validarCorpo(req.body);

  if (resultado.erro) {
    return res.status(400).json({ erro: resultado.erro });
  }

  const dados = resultado.dados;

  try {
    const existe = await anotacoesModel.existe(id, idUsuario, idEmpresa);

    if (!existe) {
      return res.status(404).json({ erro: "Anotação não encontrada" });
    }

    if (dados.idTicket) {
      const pertence = await anotacoesModel.ativoPertenceAEmpresa(
        dados.idTicket,
        idEmpresa,
      );

      if (!pertence) {
        return res.status(400).json({
          erro: "Este ativo não está na carteira da sua empresa.",
        });
      }
    }

    await anotacoesModel.atualizar(id, idUsuario, idEmpresa, dados);

    return res.status(200).json({
      mensagem: "Anotação atualizada com sucesso!",
    });
  } catch (erro) {
    console.error("Erro ao atualizar anotação:", erro);

    return res.status(500).json({
      erro: "Erro ao atualizar anotação",
    });
  }
}

async function remover(req, res) {
  const { idUsuario, idEmpresa } = identificar(req);

  if (!idUsuario || !idEmpresa) {
    return res.status(400).json({
      erro: "Não foi possível identificar o usuário autenticado",
    });
  }

  const id = lerId(req.params.id);

  if (!id) {
    return res.status(400).json({ erro: "Anotação inválida." });
  }

  try {
    const removida = await anotacoesModel.deletar(id, idUsuario, idEmpresa);

    if (!removida) {
      return res.status(404).json({ erro: "Anotação não encontrada" });
    }

    return res.status(200).json({
      mensagem: "Anotação removida com sucesso!",
    });
  } catch (erro) {
    console.error("Erro ao remover anotação:", erro);

    return res.status(500).json({
      erro: "Erro ao remover anotação",
    });
  }
}

module.exports = {
  listar,
  criar,
  atualizar,
  remover,
};
