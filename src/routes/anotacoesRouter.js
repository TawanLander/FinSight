const express = require("express");
const router = express.Router();
const anotacoesController = require("../controllers/anotacoesController");
const { autenticarToken } = require("../middlewares/authMiddleware");

router.use(autenticarToken);

router.get("/", (req, res) => anotacoesController.listar(req, res));
router.post("/", (req, res) => anotacoesController.criar(req, res));
router.put("/:id", (req, res) => anotacoesController.atualizar(req, res));
router.delete("/:id", (req, res) => anotacoesController.remover(req, res));

module.exports = router;
