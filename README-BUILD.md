Building Flexdock
--------------------------

To build this project you need JDK 21+ and Maven 3.6.3+.
The resulting jars target Java 8.

From this directory you should be able to build everything by running
the command

    mvn clean install

The build checks the code with Checkstyle (rules in `check_style.xml`) and,
from the `verify` phase on, with PMD (rules in `pmd-ruleset.xml`); it fails on
any violation.

This will install `flexdock` into your local maven cache. In order to use it in
a `maven` project add

    <dependency>
        <groupId>org.flexdock</groupId>
        <artifactId>flexdock-core</artifactId>
        <version>1.4</version>
        <type>jar</type>
    </dependency>
    <dependency>
        <groupId>com.jgoodies</groupId>
        <artifactId>jgoodies-looks</artifactId>
        <version>2.7.0</version>
        <type>jar</type>
    </dependency>
    <dependency>
        <groupId>org.flexdock</groupId>
        <artifactId>flexdock-view</artifactId>
        <version>1.4</version>
        <type>jar</type>
    </dependency>
    <dependency>
        <groupId>org.flexdock</groupId>
        <artifactId>flexdock-perspective</artifactId>
        <version>1.4</version>
        <type>jar</type>
    </dependency>
    <dependency>
        <groupId>org.flexdock</groupId>
        <artifactId>flexdock-drag</artifactId>
        <version>1.4</version>
        <type>jar</type>
    </dependency>

Running The Demos
--------------------------

Simply run

    cd flexdock-demo
    mvn package
    java -jar flexdock-demo/target/flexdock-demo-1.4.jar

which will run a launcher for all available demos.
