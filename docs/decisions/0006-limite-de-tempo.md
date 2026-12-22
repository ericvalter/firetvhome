# 6. Limite de tempo por serviço de acessibilidade

Data: 2026-12-22

**Contexto:** o controle da Amazon limita o tempo só dentro de um perfil infantil, com os aplicativos liberados um a um. Aqui o pedido é um tempo único para a TV inteira. Sem root, um app comum não fecha outros apps nem pode impedir a própria remoção.

**Decisão:** um segundo serviço de acessibilidade, separado do botão Home, conta o tempo e cobre a tela com uma janela que recebe o controle remoto. Ao bloquear, ele pede o foco de áudio e abre o launcher, para o app de baixo parar. A contagem usa o relógio interno do aparelho e é gravada a cada 30 segundos. O dia só avança, nunca volta, e usa o fuso de quando a senha foi criada. As configurações da TV pedem a senha, porque é por elas que se desinstala ou para o app.

**Saída de emergência:** um comando adb, aceito só de quem tem a permissão `DUMP` (o adb e o sistema), desliga o limite. Se o serviço falhar, a TV fica liberada, não presa.

**O que não dá para impedir:** restaurar a TV de fábrica, usar um computador com adb já autorizado, trocar a entrada HDMI, usar os aplicativos da própria televisão e perder até 30 segundos de contagem ao tirar da tomada. Entre ligar a TV e o serviço iniciar, há alguns segundos sem bloqueio. Sem internet depois de ligar, o relógio pode estar errado; nesse caso vale o tempo do dia, mas não o horário permitido.

**Consequência:** depende do que o Fire OS deixa cobrir. Falta confirmar na TV o painel rápido, a Alexa e o nome do app de configurações.
