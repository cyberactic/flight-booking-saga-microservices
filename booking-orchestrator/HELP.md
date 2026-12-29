# Getting Started

### Reference Documentation
For further reference, please consider the following sections:

* [Official Apache Maven documentation](https://maven.apache.org/guides/index.html)
* [Spring Boot Maven Plugin Reference Guide](https://docs.spring.io/spring-boot/3.5.7/maven-plugin)
* [Create an OCI image](https://docs.spring.io/spring-boot/3.5.7/maven-plugin/build-image.html)
* [Spring Web](https://docs.spring.io/spring-boot/3.5.7/reference/web/servlet.html)
* [Spring for Apache Kafka](https://docs.spring.io/spring-boot/3.5.7/reference/messaging/kafka.html)

### Guides
The following guides illustrate how to use some features concretely:

* [Building a RESTful Web Service](https://spring.io/guides/gs/rest-service/)
* [Serving Web Content with Spring MVC](https://spring.io/guides/gs/serving-web-content/)
* [Building REST services with Spring](https://spring.io/guides/tutorials/rest/)

### Maven Parent overrides

Due to Maven's design, elements are inherited from the parent POM to the project POM.
While most of the inheritance is fine, it also inherits unwanted elements like `<license>` and `<developers>` from the parent.
To prevent this, the project POM contains empty overrides for these elements.
If you manually switch to a different parent and actually want the inheritance, you need to remove those overrides.

### Kafka commands
3 working commands for Kafka 2.13-4.4.0 on Windows, run from C:\kafka_2.13-4.4.0>:

1. First-Time Setup (Run Once)
Generate a unique Cluster ID and format your local storage directory:

    1.  Generate Cluster UUID:
        bin\windows\kafka-server-start.bat config\server.properties
    2. Format Storage (Standalone KRaft Mode):
        bin\windows\kafka-storage.bat format --standalone -t <YOUR-UUID> -c config\server.properties


2. Daily Startup (Run Whenever You Develop)
Now that your storage is formatted and you patched the wmic check, you only need this single command whenever you want to start Kafka:
    3. Start Kafka Server:
        bin\windows\kafka-server-start.bat config\server.properties

### Swagger
http://localhost:8181/swagger-ui/index.html#/flight-booking-orchestrator-controller/startSaga
click on TryOut
change Request body to

{
"flightId": "FLIGHT_101",
"seatIds": [
"12A", "12B"
],
"userId": "Test1",
"amount": 1000
}