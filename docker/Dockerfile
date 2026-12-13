# Stage 1: Build stage
# The distribution does not depend on the target platform, so it is built once on the platform of the builder,
# instead of once per target platform under emulation, i.e., the arm64 build took 17 minutes under QEMU
FROM --platform=$BUILDPLATFORM amazoncorretto:17 AS build

# findutils provides xargs, which the Gradle 9 wrapper script requires
RUN yum install -y tar unzip findutils

ARG DEBIAN_FRONTEND=noninteractive
ENV TZ=GMT

COPY . /opt/refactoringminer/

RUN /opt/refactoringminer/gradlew -x test -p /opt/refactoringminer build -PbuildVersion=DockerBuild
RUN unzip /opt/refactoringminer/build/distributions/RefactoringMiner-DockerBuild.zip -d /opt/refactoringminer/build/distributions

# Stage 2: Runtime stage
# Use Alpine Linux as the base image
FROM alpine:latest

# Install OpenJDK 17 JRE from the Alpine package repository
RUN apk add --no-cache openjdk17-jre

# Set environment variables for Java
ENV JAVA_HOME=/usr/lib/jvm/default-jvm
ENV PATH="$JAVA_HOME/bin:${PATH}"
ENV REFACTORINGMINER_WEBDIFF_BIND_HOST=0.0.0.0
ENV REFACTORINGMINER_WEBDIFF_PUBLIC_HOST=127.0.0.1

RUN apk add --no-cache libc6-compat libgcc
RUN mkdir -p /diff/left /diff/right

COPY --from=build /opt/refactoringminer/build/distributions/RefactoringMiner-DockerBuild /opt/refactoringminer/
RUN ln -s /opt/refactoringminer/bin/RefactoringMiner /usr/bin/refactoringminer

ENV LANG=C.UTF-8
EXPOSE 6789

WORKDIR /diff
ENTRYPOINT ["refactoringminer"]
