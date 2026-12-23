///usr/bin/env -S -u TORNADOVM_HOME jbang "$0" "$@" ; exit $?
//JAVA 25+
//DESCRIPTION Two neural networks learn your picture while you look, in Java on the GPU. Quarkus, jitNN, TornadoVM
//DEPS io.quarkus:quarkus-bom:4.0.1@pom
//DEPS io.quarkus:quarkus-rest-jackson
//DEPS io.quarkus:quarkus-websockets-next
//DEPS ai.beestream:jitnn-nn:0.3.0
//DEPS io.github.beehive-lab:tornado-api:8.3.1-jdk22plus
//DEPS io.github.beehive-lab:tornado-runtime:8.3.1-jdk22plus
//DEPS io.github.beehive-lab:tornado-drivers-cuda:8.3.1-jdk22plus
//DEPS io.github.beehive-lab:tornado-drivers-metal:8.3.1-jdk22plus
//DEPS io.github.beehive-lab:tornado-cublas:8.3.1-jdk22plus
//DEPS io.github.beehive-lab:tornado-cudnn:8.3.1-jdk22plus
//DEPS io.github.beehive-lab:tornado-mlx:8.3.1-jdk22plus
//SOURCES src/main/java/demo/learn/Lesson.java
//SOURCES src/main/java/demo/learn/Main.java
//SOURCES src/main/java/demo/learn/Start.java
//SOURCES src/main/java/demo/learn/Network.java
//SOURCES src/main/java/demo/learn/SchoolApi.java
//SOURCES src/main/java/demo/learn/School.java
//SOURCES src/main/java/demo/learn/SchoolSocket.java
//FILES application.properties=src/main/resources/application.properties
//FILES META-INF/resources/app.js=src/main/resources/META-INF/resources/app.js
//FILES META-INF/resources/index.html=src/main/resources/META-INF/resources/index.html
//FILES META-INF/resources/pictures/earth.jpg=src/main/resources/META-INF/resources/pictures/earth.jpg
//FILES META-INF/resources/pictures/night.jpg=src/main/resources/META-INF/resources/pictures/night.jpg
//FILES META-INF/resources/pictures/wave.jpg=src/main/resources/META-INF/resources/pictures/wave.jpg
//FILES META-INF/resources/style.css=src/main/resources/META-INF/resources/style.css
//FILES code/Network.java=src/main/java/demo/learn/Network.java
//FILES code/Lesson.java=src/main/java/demo/learn/Lesson.java
//COMPILE_OPTIONS -parameters
//RUNTIME_OPTIONS --enable-native-access=ALL-UNNAMED -XX:MaxDirectMemorySize=16g
