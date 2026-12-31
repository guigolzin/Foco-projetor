# Foco Projetor

App para ajustar o **foco elétrico** do projetor quando você perdeu ou esqueceu o controle remoto.

Feito para projetores Android com a placa **Amlogic T950S (`t950s_be311`)**, vendidos com nomes como T15 Pro, HY300 e HY320.

*English: a tiny Android app that drives the electric focus motor on `t950s_be311` (Amlogic T950S) projectors when the original remote is lost. Install it on the projector, then press ◀ / ▶, or open the address it shows on your phone.*

## Serve no meu projetor?

No projetor, abra **Configurações → Sobre** e veja o **Número da versão**. Se começar com `be311-13`, vale a pena tentar.

Vários projetores iguais por fora usam placas diferentes (Allwinner H713, Rockchip, HiSilicon). Neles este app não funciona. Modelos com anel de foco manual também não têm motor para mover.

**Testado em:** um T15 Pro (aparece como `V100`), Android 13, versão `be311-13 TQ2A.20250917`. Testou em outro? Abra uma issue contando o resultado.

## Como usar

1. Sem o controle, ligue um **mouse USB** no projetor. Com ele dá para parear o celular como controle Bluetooth, usando o app [Bluetooth Remote](https://f-droid.org/packages/com.atharok.btremote/).
2. Baixe o [`foco-projetor.apk`](apk/foco-projetor.apk) e passe para o projetor por pendrive ou pelo [PairDrop](https://pairdrop.net).
3. Instale e abra. Espere aparecer **"Motor encontrado"**.
4. Use as setas ◀ ▶, clique em **F −** / **F +** ou abra no celular o endereço que aparece na tela.

Se a lente raspar, ela chegou ao fim do curso: volte para o outro lado.

### "Ainda sem acesso ao motor"

Ligue a **Depuração USB** nas Opções do desenvolvedor e volte ao app. Se continuar, abra no celular o endereço da tela e toque em **Copiar relatório**. Ele mostra o que o app encontrou. **Leia antes de publicar em uma issue**, porque lista os apps de sistema e algumas propriedades do aparelho.

## Como funciona

O motor é controlado pelo arquivo `/sys/devices/platform/motor0/motor_ctrl`:

| Valor | Efeito |
|---|---|
| `2,1` | gira para um lado |
| `1,1` | gira para o outro |
| `0,1` | para |

Cada toque é um pulso de cerca de 0,1 s que sempre termina com `0,1`. O app tenta chegar ao arquivo, nesta ordem:

1. escrita direta;
2. `su`;
3. ADB do próprio projetor (`127.0.0.1:5555`);
4. serviço `SystemControl` da Amlogic.

O relatório também procura os códigos infravermelhos de foco na tabela do sistema, o que ajuda a configurar um controle universal.

## Segurança

- A única permissão é a de internet, usada para a página do celular e para o ADB local. O app não envia nada para fora.
- A página (porta 8099) **não tem senha**: enquanto o app está na tela, quem estiver na mesma rede pode mover o foco e ler o relatório.
- Desligue a Depuração USB quando terminar.
- Há relatos de [firmware com porta dos fundos](https://github.com/tqhit/cleanyourprojector) em projetores com essa placa. Evite usar contas importantes neles.

## Montar e testar

```bash
./montar.sh    # gera saida/foco-projetor.apk (Linux, JDK 17+)
./testar.sh    # testa com um ADB simulado (python3 + cryptography)
```

SHA-256 do APK publicado:

```
d25acdbb77efed08ea6c8752a95bec29076259721ce468fe265e245b2f4c5f40
```

## Créditos

- [tqhit/cleanyourprojector](https://github.com/tqhit/cleanyourprojector) e quem contribuiu na [issue 2](https://github.com/tqhit/cleanyourprojector/issues/2): documentação do motor de foco dessa placa.
- [Karavell511/home-remote](https://github.com/Karavell511/home-remote): controle completo para projetores com firmware Jixin. Se o seu for desse tipo, use o dele.

O código foi escrito com a ajuda do Claude, da Anthropic.

Licença [MIT](LICENSE). Projeto independente, sem ligação com os fabricantes. Use por sua conta e risco.
