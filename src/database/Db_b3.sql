CREATE DATABASE IF NOT EXISTS finsight;

USE finsight;

CREATE TABLE
    empresa (
        id INT AUTO_INCREMENT PRIMARY KEY,
        nome VARCHAR(80),
        cnpj CHAR(14),
        codigo CHAR(8),
        dt_cadastro DATETIME DEFAULT CURRENT_TIMESTAMP,
        UNIQUE KEY uk_empresa_cnpj (cnpj),
        UNIQUE KEY uk_empresa_codigo (codigo)
    );

CREATE TABLE
    usuario (
        id INT AUTO_INCREMENT PRIMARY KEY,
        id_empresa INT,
        nome VARCHAR(50),
        email VARCHAR(255),
        senha VARCHAR(255),
        acesso ENUM ('leitor', 'editor', 'gestor', 'dono') DEFAULT 'leitor',
        dt_nascimento DATE,
        celular VARCHAR(20),
        cpf VARCHAR(14),
        rg VARCHAR(14),
        estado_civil VARCHAR(20),
        genero VARCHAR(30),
        UNIQUE KEY uk_usuario_email (email),
        CONSTRAINT fk_usuario_empresa FOREIGN KEY (id_empresa) REFERENCES empresa (id) ON DELETE CASCADE
    );

CREATE TABLE
    token (
        id INT AUTO_INCREMENT PRIMARY KEY,
        id_usuario INT,
        token VARCHAR(1000),
        data_expiracao DATETIME,
        CONSTRAINT fk_token_usuario FOREIGN KEY (id_usuario) REFERENCES usuario (id) ON DELETE CASCADE
    );

CREATE TABLE
    historico_upload (
        id INT AUTO_INCREMENT PRIMARY KEY,
        id_usuario INT,
        id_empresa INT,
        nome_arquivo VARCHAR(150),
        tamanho_arquivo BIGINT,
        data_hora_envio DATETIME,
        status_processamento VARCHAR(50),
        motivo_falha VARCHAR(200),
        CONSTRAINT fk_historico_upload_usuario FOREIGN KEY (id_usuario) REFERENCES usuario (id) ON DELETE CASCADE,
        CONSTRAINT fk_historico_upload_empresa FOREIGN KEY (id_empresa) REFERENCES empresa (id) ON DELETE CASCADE
    );

CREATE TABLE
    importacao_planilha (
        chave_objeto VARCHAR(255) CHARACTER
        SET
            ascii COLLATE ascii_bin PRIMARY KEY,
            usuario_id INT NOT NULL,
            hash_sha256 CHAR(64) NOT NULL UNIQUE,
            importado_em DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
            CONSTRAINT fk_importacao_planilha_usuario FOREIGN KEY (usuario_id) REFERENCES usuario (id) ON DELETE CASCADE
    );

CREATE TABLE
    logs (
        id INT AUTO_INCREMENT PRIMARY KEY,
        tabela_referencia VARCHAR(100),
        descricao VARCHAR(1000),
        dt_hora DATETIME DEFAULT CURRENT_TIMESTAMP,
        origem VARCHAR(20),
        acao ENUM ('INSERT', 'UPDATE', 'DELETE')
    );

CREATE TABLE
    tickets (
        id INT AUTO_INCREMENT PRIMARY KEY,
        ticker VARCHAR(10) UNIQUE
    );

CREATE TABLE
    cotacao_historico (
        id INT AUTO_INCREMENT PRIMARY KEY,
        id_tickets INT,
        data_fechamento DATE,
        preco_max DECIMAL(15, 4),
        preco_min DECIMAL(15, 4),
        preco_adj_close DECIMAL(15, 4),
        CONSTRAINT fk_cotacao_historico_ticket FOREIGN KEY (id_tickets) REFERENCES tickets (id)
    );

CREATE TABLE
    carteira (
        id INT AUTO_INCREMENT PRIMARY KEY,
        idEmpresa INT,
        idTicket INT,
        dt_inclusao DATETIME DEFAULT CURRENT_TIMESTAMP,
        CONSTRAINT fk_carteira_empresa FOREIGN KEY (idEmpresa) REFERENCES empresa (id) ON DELETE CASCADE,
        CONSTRAINT fk_carteira_ticket FOREIGN KEY (idTicket) REFERENCES tickets (id),
        CONSTRAINT uk_carteira_empresa_ticket UNIQUE (idEmpresa, idTicket)
    );

CREATE TABLE
    IF NOT EXISTS anotacao (
        id INT AUTO_INCREMENT PRIMARY KEY,
        id_usuario INT NOT NULL,
        id_empresa INT NOT NULL,
        id_ticket INT NULL,
        titulo VARCHAR(100) NOT NULL,
        texto VARCHAR(2000) NOT NULL,
        dt_criacao DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
        dt_atualizacao DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
        CONSTRAINT fk_anotacao_usuario FOREIGN KEY (id_usuario) REFERENCES usuario (id) ON DELETE CASCADE,
        CONSTRAINT fk_anotacao_empresa FOREIGN KEY (id_empresa) REFERENCES empresa (id) ON DELETE CASCADE,
        CONSTRAINT fk_anotacao_ticket FOREIGN KEY (id_ticket) REFERENCES tickets (id) ON DELETE SET NULL,
        INDEX idx_anotacao_usuario (id_usuario, dt_atualizacao)
    );
