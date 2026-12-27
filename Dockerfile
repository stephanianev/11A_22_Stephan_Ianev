# Builds the image of the Password Vault in two stages. The first stage compiles the app and
# needs the JDK, Maven and the source code. The second stage is the final image: it copies
# only the finished jar, so none of the build tools end up in it.

# ---------- Stage 1: build the jar ----------
FROM eclipse-temurin:25-jdk-resolute AS build
WORKDIR /build

# Docker reuses a finished step while its input files are unchanged. The libraries are
# downloaded before the source code is copied, so a code change does not download them again.
COPY mvnw pom.xml ./
COPY .mvn/ .mvn/
RUN ./mvnw --batch-mode dependency:go-offline

# The tests are not run here: the GitHub workflow runs them before it builds the image, and
# the PostgreSQL tests need Docker, which is not available inside an image build.
COPY src/main/ src/main/
RUN ./mvnw --batch-mode package -DskipTests

# ---------- Stage 2: the image that runs ----------
FROM eclipse-temurin:25-jre-resolute

# ttyd shows a terminal program in the browser. The vault is a console app and refuses to
# start without a real terminal; ttyd gives it one for each browser session.
RUN apt-get update \
    && apt-get install --yes --no-install-recommends ttyd \
    && rm -rf /var/lib/apt/lists/*

# The app runs as a user without special rights, not as root. The id is a number because
# Kubernetes can check "not root" only when it sees a number.
RUN useradd --uid 10001 --no-create-home vault
WORKDIR /app
COPY --from=build /build/target/password-vault.jar ./
USER 10001

EXPOSE 7681

# --writable       ttyd ignores the keyboard without it.
# --max-clients 1  One browser session at a time. An H2 file can be opened by only one copy of
#                  the app, but PostgreSQL would let several change the same vault at once.
# --check-origin   Refuses connections that another website, open in the same browser, tries
#                  to make to this terminal.
ENTRYPOINT ["ttyd", "--port", "7681", "--writable", "--max-clients", "1", "--check-origin", \
            "java", "-jar", "password-vault.jar"]
