# Light Wars AR — Laser Tag AR offline para 2 celulares Android

Jogue laser tag em realidade aumentada, 1 contra 1, entre **dois celulares Android, sem internet**.

- **Conexão direta celular-a-celular:** Google Nearby Connections (Wi-Fi Direct + Bluetooth). Funciona em qualquer lugar, sem roteador.
- **Detecção de acerto pela câmera, no próprio aparelho:** CameraX + Google ML Kit Pose Detection.
  Com o adversário na mira, toque em **FOGO**: corpo = `12` de dano, cabeça = `24` (crítico).
- **Mira inteligente:** branca (sem alvo), **verde-água** (corpo travado) e **dourada** (cabeça travada).
- **FLASH:** ofusca a tela do adversário por 2 segundos e acende a lanterna do seu celular (recarga de 10s).
- **Vida 100**, contagem regressiva, tela de vitória/derrota e **revanche** sem reconectar.

## Gerar o APK pelo GitHub (sem PC)
1. Envie este projeto para um repositório no GitHub (incluindo a pasta `.github/workflows`).
2. Abra a aba **Actions** → **Build Android APK** → **Run workflow**.
3. Após ~5 minutos, abra a execução concluída e baixe **LightWarsAR-Local-APK**. Use `app-arm64-v8a-debug.apk` (~35 MB, celulares atuais) ou `app-universal-debug.apk` (~90 MB, qualquer aparelho).
4. Instale nos dois celulares (permita "Instalar apps desconhecidos" se solicitado).

## Gerar o APK no PC (Android Studio)
1. Abra a pasta no **Android Studio** e aguarde o Gradle Sync.
2. **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
3. O arquivo fica em `app/build/outputs/apk/debug/` (versão por processador + universal).

## Como jogar
1. Ligue **Wi-Fi** e **Bluetooth** nos dois celulares (não precisa de internet).
2. Abra **Light Wars AR Local** e permita Câmera e Dispositivos próximos/Localização.
3. Celular 1 toca em **HOSPEDAR PARTIDA**; celular 2 toca em **ENTRAR NA PARTIDA**.
4. Após a contagem, aponte a câmera para o adversário e toque em **FOGO** ou **FLASH**.

## Estrutura técnica
| Arquivo | Função |
|---|---|
| `GameRules.kt` | Vida, dano, tempos de recarga |
| `Message.kt` | Protocolo de mensagens entre os celulares (validado contra valores inválidos) |
| `HitDetector.kt` | Decide cabeça / corpo / erro a partir dos pontos do corpo |
| `PoseAnalyzer.kt` | Liga a câmera ao ML Kit |
| `NearbyManager.kt` | Hospedar, procurar e conectar via Nearby Connections |
| `GameActivity.kt` | Partida: HUD, tiros, flash, fim de jogo, revanche |
| `MainActivity.kt` | Menu inicial e permissões |

Cada celular é a autoridade da **própria** vida: quem atira envia o acerto; quem recebe aplica o dano e devolve a vida atualizada.

Testes automáticos: `./gradlew testDebugUnitTest`
