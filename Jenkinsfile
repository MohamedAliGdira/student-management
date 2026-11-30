pipeline {
    agent any

    tools {
        jdk 'JDK17'
        maven 'M2_HOME'
    }

    environment {
        IMAGE_NAME = 'medaligdira/student-management'
        IMAGE_TAG  = "${env.BUILD_NUMBER}"
    }

    triggers {
        pollSCM('H/5 * * * *')
    }

    stages {
        stage('Commit') {
            steps {
                sh 'git log -1 --pretty=format:"%h %an %s"'
            }
        }

        stage('Build') {
            steps {
                sh 'mvn -B clean package -DskipTests'
            }
        }

        stage('Test unitaire') {
            steps {
                sh 'mvn -B test'
            }
            post {
                always {
                    junit 'target/surefire-reports/*.xml'
                }
            }
        }

        stage('Analyse SonarQube') {
            tools {
                jdk 'JDK21'
            }
            steps {
                withSonarQubeEnv('sonarqube') {
                    sh '''
                        java -version

                        mvn -B sonar:sonar \
                            -Dsonar.projectKey=student-management-main \
                            -Dsonar.projectName=student-management-main
                    '''
                }
            }
        }

        stage('Quality Gate') {
            steps {
                timeout(time: 5, unit: 'MINUTES') {
                    waitForQualityGate abortPipeline: true
                }
            }
        }

        stage('Deploy to Nexus') {
            steps {
                withCredentials([usernamePassword(
                    credentialsId: 'nexus-credentials',
                    usernameVariable: 'NEXUS_USER',
                    passwordVariable: 'NEXUS_PASS'
                )]) {
                    sh '''
                        set +x

                        cat > settings-jenkins.xml <<SETTINGS
<settings xmlns="http://maven.apache.org/SETTINGS/1.2.0">
    <servers>
        <server>
            <id>nexus-releases</id>
            <username>${NEXUS_USER}</username>
            <password>${NEXUS_PASS}</password>
        </server>
        <server>
            <id>nexus-snapshots</id>
            <username>${NEXUS_USER}</username>
            <password>${NEXUS_PASS}</password>
        </server>
    </servers>
    <mirrors>
        <mirror>
            <id>nexus-public</id>
            <mirrorOf>*</mirrorOf>
            <url>http://localhost:8081/repository/maven-public/</url>
        </mirror>
    </mirrors>
</settings>
SETTINGS

                        chmod 600 settings-jenkins.xml

                        mvn -B deploy -DskipTests \
                            -s settings-jenkins.xml
                    '''
                }
            }
            post {
                always {
                    sh 'rm -f settings-jenkins.xml'
                }
            }
        }

        stage('Docker Build') {
            steps {
                sh """
                    docker build \
                        -t ${IMAGE_NAME}:${IMAGE_TAG} \
                        -t ${IMAGE_NAME}:latest .
                """
            }
        }

        stage('Docker Push') {
            steps {
                withCredentials([usernamePassword(
                    credentialsId: 'dockerhub-credentials',
                    usernameVariable: 'DH_USER',
                    passwordVariable: 'DH_PASS'
                )]) {
                    sh '''
                        echo "$DH_PASS" | docker login \
                            -u "$DH_USER" --password-stdin
                    '''

                    sh "docker push ${IMAGE_NAME}:${IMAGE_TAG}"
                    sh "docker push ${IMAGE_NAME}:latest"
                }
            }
        }

        stage('Deploy to Kubernetes') {
            steps {
                sh '''
                    export KUBECONFIG=/etc/rancher/k3s/k3s.yaml

                    echo "Deploying image: ${IMAGE_NAME}:${IMAGE_TAG}"

                    kubectl apply -f k8s/app.yaml

                    kubectl set image deployment/student-management \
                        student-management=${IMAGE_NAME}:${IMAGE_TAG} \
                        -n student-management

                    kubectl rollout status deployment/student-management \
                        -n student-management \
                        --timeout=180s

                    kubectl get pods -n student-management
                '''
            }
        }
    }

    post {
        always {
            sh 'docker logout || true'
            sh 'rm -f settings-jenkins.xml'
        }

        success {
            archiveArtifacts artifacts: 'target/*.jar', fingerprint: true
            echo "Pipeline succeeded: Docker image ${IMAGE_NAME}:${IMAGE_TAG} pushed and Maven artifact deployed to Nexus."
        }

        failure {
            echo 'Pipeline failed: check the Console Output for details.'
        }
    }
}
