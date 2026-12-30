<p align="center"><img src="logo-zcci.png" width="140"></p>

# ZCCI Converter

Um aplicativo Android que comprime ROMs de Nintendo 3DS para o formato .zcci,para o emulador Azahar. Ajuda a economizar espaço no celular sem precisar de computador.

## Capturas de tela
<img src="docs/prints/1.png" width="240"> <img src="docs/prints/2.png" width="240"> <img src="docs/prints/3.png" width="240">

## Recursos
- Comprime .3ds e .cci para .zcci
- Extrai .zcci de volta para .3ds ou .cci
- Verifica pelo cabeçalho se a ROM está criptografada
- Processa um arquivo ou uma pasta inteira
- 4 níveis de compressão e escolha de núcleos do processador para acelerar compressão em massa
- Mostra o tamanho antes e depois
- Continua em segundo plano e permite cancelar
- Pode apagar o original depois de conferir
- Tema claro, escuro ou do sistema, e Material You
- Suporte a 8 idiomas

## Como usar

### Comprimir (.3ds ou .cci → .zcci)
1. Toque em **Comprimir**.
2. Escolha **Um arquivo** ou **Pasta inteira**.
3. Selecione a ROM descriptografada ou a pasta.
4. Toque em **Iniciar**. Com um arquivo, escolha onde salvar; na pasta, o resultado fica nela.

O nível de compressão fica em **⚙ → Desempenho**.

### Extrair (.zcci → .3ds ou .cci)
1. Toque em **Extrair**.
2. Escolha um arquivo ou pasta e o formato de saída.
3. Selecione e toque em **Iniciar**.

### Verificar criptografia
1. Toque em **Verificar**.
2. Selecione um .3ds, .cci ou uma pasta.
3. Toque em **Iniciar** e veja o resultado. Nada é alterado.

## Avisos
Use apenas dumps descriptografados dos seus próprios jogos. Guarde os originais até testar o `.zcci` no emulador.

## Compilar
Pelo GitHub: aba **Actions → Build Android APK → Run workflow**.

## Créditos
- Criado e dirigido por [Yorimh](https://github.com/Yorimh)
- Código escrito com ajuda de IA: versão inicial com ChatGPT; correções, compilação e novos recursos com Claude
- Formato Z3DS: [Azahar](https://github.com/azahar-emu/azahar)
- [Zstandard](https://github.com/facebook/zstd), licença em `app/src/main/assets/zstd-license.txt`
