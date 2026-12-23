# 📺 homelab-tv

> **Reviva uma Android TV antiga e lenta (~940 MB de RAM) em uma tela inicial rápida e sem anúncios + painel NOC Grafana/Zabbix + Despertador nativo + Controle PWA pelo celular.**

🇧🇷 Português | [🇺🇸 Read in English](README.md)

[![Build & Test APKs](https://github.com/AlexandreAlan/homelab-tv/actions/workflows/ci-release.yml/badge.svg)](https://github.com/AlexandreAlan/homelab-tv/actions/workflows/ci-release.yml)
[![Release](https://img.shields.io/github/v/release/AlexandreAlan/homelab-tv)](https://github.com/AlexandreAlan/homelab-tv/releases)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)
[![Platform: Android TV](https://img.shields.io/badge/Plataforma-Android%20TV%2011+-green.svg)](#arquitetura)
[![Baseado em: cleanyourtv](https://img.shields.io/badge/Baseado%20em-Gathin23%2Fcleanyourtv-orange.svg)](https://github.com/Gathin23/cleanyourtv)

---

## Por que eu criei este projeto

A TV do meu quarto é uma **TCL 32L5A mais antiga (Android TV 11, ~940 MB de RAM)**. De fábrica, o launcher padrão era travado, cheio de recomendações/anúncios e vivia engasgando por falta de memória.

Depois de trocar o launcher e desativar 12 pacotes de bloatware de forma 100% reversível, **a TV ficou muito mais rápida e fluida de usar no dia a dia (~348 MB de RAM livres em repouso)** — e ainda transformei a mesma tela em algo muito útil pra minha rotina de infraestrutura/homelab:
1. **Uma TV rápida, limpa e sem propagandas** para Netflix, Prime Video, YouTube, Disney+ e Brave.
2. **Um painel NOC direto da cama** — abrir meus dashboards do **Grafana / Zabbix** em tela cheia (com rotação automática e auto-scroll) para saber como estão meus servidores e serviços sem nem sair da cama, além de um **Despertador/Temporizador nativo** na TV e um **app web (PWA) no celular** para trocar o papel de parede e ajustar o alarme pelo Wi-Fi.

### Créditos e Transparência

Este projeto **não** reinventa a roda escondendo a origem: ele é um redesign pessoal e extensão voltada para homelab **baseado no incrível [`Gathin23/cleanyourtv`](https://github.com/Gathin23/cleanyourtv)** (Licença MIT, Copyright © 2026 Gathin).

Mantive integralmente a licença MIT e os créditos originais ([`LICENSE`](LICENSE) e [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md)), construindo em cima dele os módulos que fazem sentido para a minha rotina:
- **`addons/web-kiosk/`** — App de modo quiosque em tela cheia para **Grafana / Zabbix**, com rotação de páginas, zoom CSS individual, auto-scroll em JS e testes unitários.
- **Extensões no `launcher/`** — Servidor HTTP local em *Foreground Service* (`:8766`) + motor persistente de Despertador que sobrevive a reinicializações.
- **`addons/tv-remote/`** — Interface nativa para Android TV com Temporizador, Alarme e Cronômetro controláveis pelo controle remoto.
- **`tv-remote-pwa/`** — PWA mobile sem backend para enviar fotos da galeria como papel de parede e controlar o despertador na rede de casa.

---

## Capturas de Tela

| Tela Inicial Limpa (Sem Anúncios) | Painel NOC Grafana (`web-kiosk`) |
| :---: | :---: |
| ![Launcher Limpo](docs/images/home-launcher.png) | ![Web Kiosk Grafana](docs/images/grafana-kiosk.jpg) |

| Despertador Nativo (`tv-remote`) | Temporizador (`tv-remote`) |
| :---: | :---: |
| ![Despertador na TV](docs/images/tv-alarm.png) | ![Temporizador na TV](docs/images/tv-timer.png) |

---

## Arquitetura

```text
┌─────────────────────────────────────────────────────────────────────────┐
│                       Android TV (940 MB RAM)                           │
│                                                                         │
│  ┌───────────────────────────────────┐   ┌───────────────────────────┐  │
│  │ Launcher Custom (com.gathin.tvhome)│  │ Add-on Web Kiosk          │  │
│  │ • Dock limpo + Ambient Glow       │   │ (web-kiosk)               │  │
│  │ • RemoteApiService (HTTP :8766)   │   │ • Rotação de dashboards   │  │
│  │ • AlarmScheduler + BootReceiver   │   │ • Zoom CSS por página     │  │
│  └──────────────▲────────────────────┘   │ • Auto-scroll em JS       │  │
│                 │ HTTP (LAN / localhost) └─────────────▲─────────────┘  │
│                 │                                      │ HTTPS          │
│  ┌──────────────┴──────────────┐                       │                │
│  │ Add-on TV Remote            │                       │                │
│  │ (Alarme/Timer/Cronômetro)   │                       │                │
│  └─────────────────────────────┘                       │                │
└─────────────────▲──────────────────────────────────────┼────────────────┘
                  │ Wi-Fi Local (:8766)                  │
     ┌────────────┴────────────┐           ┌─────────────┴─────────────┐
     │ Companion PWA (Celular) │           │ Infraestrutura / Homelab  │
     │ (tv-remote-pwa)         │           │ Grafana • Zabbix • Status │
     │ • Galeria → JPEG 1080p  │           └───────────────────────────┘
     │ • Ligar/Desligar Alarme │
     └─────────────────────────┘
```

---

## Principais Recursos

### 1. Web Kiosk para Grafana / Zabbix (`addons/web-kiosk`)
- **Tela cheia real:** WebView imersivo sem barra de endereços ou menus de navegador.
- **Rotação automática de dashboards:** alterna entre várias URLs no tempo configurado (`rotate_seconds`), sem depender de playlist do Grafana.
- **Zoom CSS por página (`zoom: 40`–`200`):** redimensiona painéis inteiros de forma fiel sem quebrar o layout.
- **Auto-scroll inteligente (`scroll_seconds`):** injeta um JavaScript leve que descobre automaticamente o container rolável interno do Grafana (`overflow: auto/scroll`) e avança tela por tela.
- **Feito para o controle remoto:** botão `OK` pula para o próximo dashboard na hora; `Voltar` sai para o launcher.
- **Com testes unitários:** inclui suíte JUnit para validação do `config.json` (`KioskConfigTest.java`).

### 2. API HTTP Local embutida (`RemoteApiService.java`, Porta `8766`)
Roda como *Foreground Service* no launcher para que o Android TV não encerre o serviço em segundo plano:

| Método | Endpoint | O que faz |
| :--- | :--- | :--- |
| `GET` | `/ping` | Verifica se a TV está acessível (`ok`) |
| `POST` | `/wallpaper` | Recebe imagem JPEG, salva `wallpaper.jpg` e atualiza o fundo da TV |
| `GET` | `/alarm` | Retorna o estado atual do alarme (`{"enabled":true,"hour":7,"minute":0}`) |
| `POST` | `/alarm` | Agenda o alarme (`{"hour":7,"minute":30}`) |
| `POST` | `/alarm/cancel` | Cancela o alarme agendado |

### 3. Companion PWA no Celular (`tv-remote-pwa`)
- HTML/CSS/JS puro — pode rodar em qualquer servidor estático da rede local (Nginx, Caddy ou `python3 -m http.server`).
- Escolhe uma foto da galeria do celular, redimensiona no próprio navegador para `1920x1080` JPEG (qualidade 85%) e envia direto para `http://<IP_DA_TV>:8766/wallpaper`.
- Permite ligar, alterar ou desligar o despertador da TV pelo celular.

### 4. Leve até em TVs com menos de 1 GB de RAM
- Testado na **TCL 32L5A (`C06`, Android TV 11, 940 MB de RAM)** — operando com **~348 MB de RAM livres** na tela inicial após desativar 12 pacotes de bloatware de forma 100% reversível.
- Veja [`docs/debloat-tcl-32l5a.md`](docs/debloat-tcl-32l5a.md) e [`docs/brave-android-tv.md`](docs/brave-android-tv.md).

---

## Como Instalar (Passo a Passo)

### Opção A — Instalar APKs Prontos *(sem precisar de Java / Android SDK)*

Baixe `homelab-tv-launcher.apk`, `homelab-tv-web-kiosk.apk` e `homelab-tv-remote.apk` em [GitHub Releases](https://github.com/AlexandreAlan/homelab-tv/releases) e instale direto via ADB:

```bash
adb connect 192.168.1.100:5555
adb install -r homelab-tv-launcher.apk
adb install -r homelab-tv-web-kiosk.apk
adb install -r homelab-tv-remote.apk
```

*(Você também pode colocar o `homelab-tv-launcher.apk` em `launcher/app/build/outputs/apk/release/app-release.apk` e rodar `SKIP_BUILD=1 TV_HOST=192.168.1.100 launcher/build-and-install.sh` para fazer a troca segura do launcher padrão e liberar as permissões automaticamente.)*

---

### Opção B — Compilar do Código-Fonte

#### Pré-requisitos
- Android TV com **Opções de Desenvolvedor → Depuração ADB (rede/USB)** ativada
- Python 3 + Java JDK 17 + Android SDK (`ANDROID_HOME` configurado)

### 1. Preparar as ferramentas ADB em Python
```bash
python3 -m venv tools/venv
tools/venv/bin/pip install -r tools/requirements.txt
TV_HOST=192.168.1.100 tools/venv/bin/python tools/tv.py --probe
```

### 2. Compilar e instalar o Launcher customizado
```bash
cd launcher
TV_HOST=192.168.1.100 ./build-and-install.sh
```

### 3. Configurar e instalar o Web Kiosk (Grafana / Zabbix)
```bash
cd addons/web-kiosk
cp config.example.json config.json
# Edite o config.json com as URLs dos seus dashboards
TV_HOST=192.168.1.100 ./install.sh config.json
```

Exemplo de `config.json`:
```json
{
    "pages": [
        {
            "url": "https://grafana.example.com/d/noc-overview?kiosk",
            "zoom": 50
        },
        {
            "url": "https://grafana.example.com/d/servers?kiosk",
            "zoom": 85,
            "scroll_seconds": 10
        }
    ],
    "rotate_seconds": 90
}
```

### 4. Instalar o Add-on de Despertador / Temporizador
```bash
cd addons/tv-remote
TV_HOST=192.168.1.100 ./build-and-install.sh
```

### 5. Subir o PWA do celular na rede local
```bash
cd tv-remote-pwa
python3 -m http.server 8095
```
Acesse `http://<IP_DO_SERVIDOR>:8095` no navegador do celular, informe o IP da TV e pronto!

---

## Aviso de Segurança

O `RemoteApiService` escuta na porta `8766` **sem autenticação** por design, pensado exclusivamente para uso na **rede local doméstica (LAN)**. Nunca exponha a porta `8766` nem a porta ADB `5555` para a internet.

---

## Licença e Créditos

Distribuído sob a **Licença MIT** — veja [`LICENSE`](LICENSE) e [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md).

Agradecimento especial ao **Gathin**, criador do [`Gathin23/cleanyourtv`](https://github.com/Gathin23/cleanyourtv), projeto open-source que serviu de base para o launcher e as ferramentas ADB deste repositório.
