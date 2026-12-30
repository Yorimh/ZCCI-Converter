# ZCCI Converter

App Android para comprimir ROMs de Nintendo 3DS (`.3ds`/`.cci`) no formato `.zcci`, do emulador Azahar, e extrair de volta.

## Recursos
- Comprimir, extrair e verificar criptografia
- Um arquivo ou uma pasta inteira (sem subpastas)
- 4 níveis de compressão e escolha de núcleos
- Cancelar e continuar em segundo plano
- Opção de apagar o original depois de conferir
- Tema claro/escuro/sistema, cores e Material You
- 8 idiomas

## Capturas de tela
<img src="docs/prints/1.png" width="240"> <img src="docs/prints/2.png" width="240"> <img src="docs/prints/3.png" width="240">

## Avisos
Use apenas dumps descriptografados dos seus próprios jogos. Guarde os originais até testar o `.zcci` no emulador.

## Compilar
Pelo GitHub: aba **Actions → Build Android APK → Run workflow**.

## Créditos
- Criado e dirigido por [Yorimh](https://github.com/Yorimh)
- Código escrito com ajuda de IA: versão inicial com ChatGPT; correções, compilação e novos recursos com Claude
- Formato Z3DS: [Azahar](https://github.com/azahar-emu/azahar)
- [Zstandard](https://github.com/facebook/zstd), licença em `app/src/main/assets/zstd-license.txt`

**English:** Android app that compresses 3DS ROMs (.3ds/.cci) to Azahar's .zcci format and restores them.
