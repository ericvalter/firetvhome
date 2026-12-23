# 7. Controle do limite por uma página na rede de casa

Data: 2026-12-23

**Contexto:** o limite de tempo precisa ser comandado pelo celular, só dentro de casa.

**Decisão:** a TV serve uma página na porta 8765, em vez de haver um app de celular. Vale para Android e iPhone, sem loja, conta ou serviço na internet. O servidor é próprio e mínimo, e a única biblioteca nova é a ZXing, que desenha o QR code. O serviço de acessibilidade do limite fica ligado para manter o processo vivo com outro app na frente.

**Segurança:** o endereço leva uma chave aleatória de 128 bits, que só aparece no QR code, atrás da senha. Por cima dela, a senha entrega uma sessão, guardada no celular. Cinco senhas erradas obrigam a esperar, sem afetar o teclado da TV. Só endereços de rede local são atendidos.

**Consequência:** a conexão é HTTP, sem criptografia, porque um certificado para um endereço de casa não seria aceito pelo navegador. Quem já está no Wi-Fi e sabe capturar o tráfego poderia ver a chave e a senha. O endereço muda se o roteador der outro à TV. O app passou a pedir a permissão `INTERNET`, exigida também para a rede local.
