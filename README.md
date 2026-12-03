# NEXUS REBOOT X — ANDROID POCKET MINI

**v1.1.0-nexus** · Launcher gamer nativo · Motor voxel procedural · Zero root

Interface cyber-cartoon inspirada no mockup fornecido (azul-cobalto, ciano elétrico, verde-lima, painéis arredondados, navegação inferior, painel rápido, perfis gráficos reais).

## O que está implementado e funcional

- **Home / Launcher real**: lista de apps instalados, busca, favoritos, recentes, abertura por Intent válida, ocultar apps, marcar como jogo.
- **Gaming Hub**: filtro de jogos (detecção automática + manual), long-press para opções.
- **Navegação inferior**: Início · Jogos · Apps · Temas · Desempenho · Config.
- **Hero + Painel Rápido**: atalhos reais para Wi-Fi, Bluetooth, Brilho, Som, etc.
- **Motor Voxel (BgView)**:
  - Céu procedural + orbe + skyline de blocos + grade em perspectiva
  - Blocos flutuantes estilo mockup
  - Partículas neon, paralaxe por acelerômetro
  - 4 cenas: Cidade Cyber · Floresta · Noite · Futurista
  - Medição de FPS e tempo de quadro do próprio renderizador
  - Redução automática de efeitos em aparelhos lentos
- **8 Perfis gráficos** que alteram parâmetros reais:
  VOXEL CLASSIC · VOXEL VIVID · CRYSTAL DEPTH · POCKET CINEMATIC · ULTRA PERFORMANCE · NEXUS CYBERPUNK · RETROID CLASSIC · CUSTOM ENGINE
- **Qualidade** (Baixo / Equilibrado / Alto) e sliders individuais (brilho, saturação, sombras, partículas, velocidade, paralaxe)
- **System Monitor**: bateria (nível + temperatura quando disponível), rede, memória do processo e do sistema, modelo, Android, tela, eventos de desempenho. Nada inventado.
- **Temas persistentes** + exportar/importar JSON + restaurar padrões
- **Configurações**: modo gamer, reduzir animações, colunas da grade, atalhos para telas oficiais do Android, definir como launcher padrão
- **GitHub Actions**: compila APK debug automaticamente

## Como gerar o APK (só com o celular)

1. Crie um repositório no GitHub.
2. Envie o **conteúdo da pasta `nexus/`** (ou desta pasta) para a raiz do repositório.
3. Actions → permita workflows → o job `Build NEXUS REBOOT X APK` roda no push ou manualmente.
4. Baixe o artefato **NEXUS-REBOOT-X-debug-apk** → extraia → `app-debug.apk`.

## Limites honestos

- Não aplica shaders globais em outros apps.
- Não faz overclock, não lê temperatura de CPU/GPU nem ping.
- Não há personagem 3D embutido (o mockup é referência visual; o motor é procedural em Canvas).
- Wallpaper animado como serviço, OpenGL ES dedicado, widgets e controles Bluetooth completos são expansões futuras.
- APK gerado é **debug** (não assinado para Play Store).

## Estrutura

```
app/src/main/java/com/nexus/rebootx/
  MainActivity.java   → shell + home + games + themes + settings
  BgView.java         → motor voxel + paralaxe + FPS
  Prefs.java          → perfis + persistência + export/import
  SystemMonitor.java  → métricas reais
```

## Versão

1.1.0-nexus — redesign visual próximo ao mockup, mais perfis, cenas, qualidade, painel rápido e funções extras.

Compilar localmente: abra no Android Studio (AGP 8.5.2, compileSdk 34, minSdk 21, Java 8).
