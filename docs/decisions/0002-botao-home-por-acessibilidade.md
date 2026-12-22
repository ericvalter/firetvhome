# 2. Botão Home por serviço de acessibilidade

Data: 2026-12-22

**Contexto:** o Fire OS ignora a escolha de launcher padrão e não deixa desativar o da Amazon. O [Home on Fire](https://github.com/toolicious/home-on-fire) relata sucesso no Fire OS 8.1.7.4 a 8.1.8.2 observando a abertura da tela da Amazon e abrindo outro app por cima.

**Decisão:** usar o mesmo princípio, em código próprio. O serviço recebe só eventos de `com.amazon.tv.launcher` e não lê o conteúdo da tela. A permissão `WRITE_SECURE_SETTINGS`, dada uma vez por ADB, permite ligar e desligar pelo app.

**Home com o launcher já na frente (2026-12-22):** há duas defesas. O serviço pede para filtrar teclas enquanto o launcher está na frente e segura a tecla Home, se a TV a entregar. O filtro é desligado fora do launcher, para não ver as teclas de outros apps nem dos jogos. Se a TV não entregar a tecla, o launcher percebe que saiu da frente sem ter aberto nada e congela a própria imagem por cima, antes de a tela da Amazon aparecer. Falta confirmar na TV qual das duas vale. O custo da primeira: segurar Home no launcher deixa de abrir o painel rápido do Fire TV.

**Consequência:** a tela da Amazon pisca antes da nossa, porque o Android só avisa o serviço depois que ela abre. Para encurtar, o serviço cobre a tela com o nosso fundo e abre o launcher sem animação. Ao ligar a TV, a passagem é maior: o sistema abre a tela da Amazon antes de iniciar o serviço. Uma atualização do Fire OS pode quebrar isso, então o código fica isolado em `home/` e o launcher funciona sem ele.
