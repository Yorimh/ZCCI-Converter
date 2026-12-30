# ZCCI Converter

Um aplicativo Android que comprime ROMs de Nintendo 3DS para o formato .zcci,para o emulador Azahar. Ajuda a economizar espaço no celular sem precisar de computador.

## Recursos
- Comprime .3ds e .cci para .zcci
- Extrai .zcci de volta para .3ds ou .cci
- Verifica pelo cabeçalho se a ROM está criptografada
- Processa um arquivo ou uma pasta inteira
- 4 níveis de compressão e escolha de núcleos
- Mostra o tamanho antes e depois
- Continua em segundo plano e permite cancelar
- Pode apagar o original depois de conferir
- Tema claro, escuro ou do sistema, e Material You
- 8 idiomas

## Como usar
1. Escolha Comprimir, Extrair ou Verificar.
2. Selecione um arquivo ou uma pasta.
3. Toque em Iniciar.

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
