async function notificarEvento(req, evento) {
  const base = process.env.S3_INTERNAL_URL;
  const token = req.cookies?.accessToken;

  if (!base || !token) {
    return;
  }

  try {
    const resposta = await fetch(`${base}/notificacoes/evento`, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${token}`,
      },
      body: JSON.stringify({ event: evento }),
      signal: AbortSignal.timeout(3000),
    });

    if (!resposta.ok) {
      console.error(
        `Notificação ${evento} recusada pelo serviço S3: HTTP ${resposta.status}`,
      );
    }
  } catch (erro) {
    console.error(`Falha ao notificar ${evento}:`, erro.message);
  }
}

module.exports = { notificarEvento };
