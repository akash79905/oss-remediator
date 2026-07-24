#!/bin/bash

echo "🚀 OSS Remediator - Live Demo"
echo "================================"

# Build
echo "📦 Building..."
./mvnw clean package -DskipTests -q

# Create demo project
echo "🔧 Creating demo project..."
mkdir -p demo-project
cat > demo-project/pom.xml << 'EOF'
<?xml version="1.0" encoding="UTF-8"?>
<project>
    <modelVersion>4.0.0</modelVersion>
    <groupId>com.demo</groupId>
    <artifactId>vulnerable-app</artifactId>
    <version>1.0.0</version>
    
    <properties>
        <maven.compiler.source>17</maven.compiler.source>
        <maven.compiler.target>17</maven.compiler.target>
    </properties>
    
    <dependencies>
        <dependency>
            <groupId>com.fasterxml.jackson.core</groupId>
            <artifactId>jackson-databind</artifactId>
            <version>2.12.1</version>
        </dependency>
        
        <dependency>
            <groupId>org.apache.logging.log4j</groupId>
            <artifactId>log4j-core</artifactId>
            <version>2.14.0</version>
        </dependency>
    </dependencies>
</project>
EOF

# Run
echo ""
echo "🔍 Running remediation..."
java -jar target/oss-remediator-*.jar --spring.config.location=classpath:/application.yml &
APP_PID=$!

sleep 5

curl -X POST http://localhost:8080/api/v1/remediate \
  -H "Content-Type: application/json" \
  -d '{"projectPath": "demo-project"}' | python3 -m json.tool 2>/dev/null || \
  curl -X POST http://localhost:8080/api/v1/remediate \
    -H "Content-Type: application/json" \
    -d '{"projectPath": "demo-project"}'

kill $APP_PID 2>/dev/null

echo ""
echo "✅ Demo complete!"