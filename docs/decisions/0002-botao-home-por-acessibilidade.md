# 2. Botão Home por serviço de acessibilidade

Data: 2026-12-22

**Contexto:** o Fire OS ignora a escolha de launcher padrão e não deixa desativar o da Amazon. O [Home on Fire](https://github.com/toolicious/home-on-fire) relata sucesso no Fire OS 8.1.7.4 a 8.1.8.2 observando a abertura da tela da Amazon e abrindo outro app por cima.

**Decisão:** usar o mesmo princípio, em código próprio. O serviço recebe só eventos de `com.amazon.tv.launcher` e não lê o conteúdo da tela. A permissão `WRITE_SECURE_SETTINGS`, dada uma vez por ADB, permite ligar e desligar pelo app.

**Consequência:** a tela da Amazon pode piscar antes da nossa. Uma atualização do Fire OS pode quebrar isso, então o código fica isolado em `home/` e o launcher funciona sem ele.
