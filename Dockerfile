# Version of the headless browser bundle used for PDF export.
# To keep in sync with quarkdown-html-pdf/scripts/chrome.properties, the version shared with the installers.
ARG HEADLESS_SHELL_VERSION=156.0.8078.12

# Build stage via Gradle
FROM eclipse-temurin:17-jdk AS builder

RUN apt-get update \
    && apt-get install -y --no-install-recommends nodejs npm \
    && apt-get clean \
    && rm -rf /var/lib/apt/lists/*

WORKDIR /app

COPY . /app

# Build the distribution
RUN ./gradlew --no-daemon installDist

# For testing purposes, replace the Gradle build with the following to reduce delays.
# RUN mkdir -p build/install
# RUN curl -L -o quarkdown.zip https://github.com/iamgio/quarkdown/releases/download/latest/quarkdown.zip \
#     && unzip quarkdown.zip -d build/install && rm quarkdown.zip

# Run stage
FROM docker.io/chromedp/headless-shell:${HEADLESS_SHELL_VERSION} AS runner

RUN apt-get update \
    && apt-get install -y --no-install-recommends \
        ca-certificates fontconfig fonts-liberation \
    && apt-get clean \
    && rm -rf /var/lib/apt/lists/*

RUN useradd -m quarkdown
USER quarkdown

ENV QD_CHROME_PATH="/headless-shell/headless-shell" \
    QD_NO_SANDBOX="true"

WORKDIR /app
COPY --from=builder /app/build/install/quarkdown quarkdown
ENV PATH="/app/quarkdown/bin:${PATH}"

ENTRYPOINT ["quarkdown"]

LABEL org.opencontainers.image.vendor="Quarkdown"
LABEL org.opencontainers.image.title="Quarkdown Docker image"
LABEL org.opencontainers.image.description="Versatile Markdown-based typesetting system."
LABEL org.opencontainers.image.authors="Giorgio Garofalo (iamgio) <info@quarkdown.com>"
LABEL org.opencontainers.image.url="https://quarkdown.com"
LABEL org.opencontainers.image.source="https://github.com/iamgio/quarkdown"
LABEL org.opencontainers.image.documentation="https://quarkdown.com/wiki"
LABEL org.opencontainers.image.licenses="GPL-3.0-only AND AGPL-3.0-only"
