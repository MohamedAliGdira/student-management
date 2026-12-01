pipeline {
    agent any

    tools {
        jdk 'JDK17'
        maven 'M2_HOME'
    }

    environment {
        IMAGE_NAME = 'medaligdira/student-management'
        IMAGE_TAG  = "${env.BUILD_NUMBER}"
        TRIVY_CACHE = '/var/lib/jenkins/.cache/trivy'
        DC_DATA = '/var/lib/jenkins/.m2/repository/org/owasp/dependency-check-data'
    }

    triggers {
        pollSCM('H/5 * * * *')
    }

    stages {
        stage('01 - Commit') {
            steps {
                sh 'git log -1 --pretty=format:"%h %an %s"'
            }
        }

        stage('02 - Gitleaks') {
            steps {
                sh '''
                    gitleaks dir . \
                        --config .gitleaks.toml \
                        --report-format json \
                        --report-path gitleaks.json \
                        --redact \
                        --exit-code 1
                '''
            }
        }

        stage('03 - Build') {
            steps {
                sh 'mvn -B clean package -DskipTests'
            }
        }

        stage('04 - Unit Tests') {
            steps {
                sh 'mvn -B test'
            }
            post {
                always {
                    junit testResults: 'target/surefire-reports/*.xml',
                          allowEmptyResults: true
                }
            }
        }

        stage('05 - OWASP Dependency-Check') {
            steps {
                sh '''
                    mvn -B org.owasp:dependency-check-maven:12.1.0:check \
                        -DdataDirectory="$DC_DATA" \
                        -DautoUpdate=false \
                        -DfailBuildOnCVSS=7 \
                        -DossindexAnalyzerEnabled=false
                '''
            }
        }

        stage('06 - SonarQube Analysis') {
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

        stage('07 - Quality Gate') {
            steps {
                timeout(time: 5, unit: 'MINUTES') {
                    waitForQualityGate abortPipeline: true
                }
            }
        }

        stage('08 - Docker Build') {
            steps {
                sh '''
                    docker build \
                        -t "$IMAGE_NAME:$IMAGE_TAG" \
                        -t "$IMAGE_NAME:latest" .
                '''
            }
        }

        stage('09 - Trivy Image Scan') {
            steps {
                sh '''
                    trivy image \
                        --cache-dir "$TRIVY_CACHE" \
                        --skip-db-update \
                        --timeout 20m \
                        --ignore-unfixed \
                        --severity HIGH,CRITICAL \
                        --exit-code 1 \
                        --format json \
                        --output trivy-image.json \
                        "$IMAGE_NAME:$IMAGE_TAG"
                '''
            }
        }

        stage('10 - Trivy Kubernetes Config Scan') {
            steps {
                sh '''
                    trivy config \
                        --ignorefile .trivyignore \
                        --severity HIGH,CRITICAL \
                        --exit-code 1 \
                        --format json \
                        --output trivy-config.json \
                        k8s/
                '''
            }
        }

        stage('11 - Kubernetes Secret Validation') {
            steps {
                sh '''
                    export KUBECONFIG=/etc/rancher/k3s/k3s.yaml

                    SECRET_KEYS="$(kubectl get secret mysql-credentials \
                        -n student-management \
                        -o go-template='{{range $key, $value := .data}}{{$key}}{{"\\n"}}{{end}}')"

                    for key in MYSQL_ROOT_PASSWORD MYSQL_DATABASE MYSQL_USER MYSQL_PASSWORD; do
                        if ! printf '%s\\n' "$SECRET_KEYS" | grep -Fxq "$key"; then
                            echo "ERROR: Missing key $key in mysql-credentials"
                            exit 1
                        fi
                    done

                    echo "Kubernetes MySQL Secret exists and contains all required keys."
                    echo "Secret values were not displayed or modified."
                '''
            }
        }

        stage('12 - Deploy to Nexus') {
            steps {
                withCredentials([usernamePassword(
                    credentialsId: 'nexus-credentials',
                    usernameVariable: 'NEXUS_USER',
                    passwordVariable: 'NEXUS_PASS'
                )]) {
                    sh '''
                        set +x
                        umask 077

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

        stage('13 - Docker Push') {
            steps {
                withCredentials([usernamePassword(
                    credentialsId: 'dockerhub-credentials',
                    usernameVariable: 'DH_USER',
                    passwordVariable: 'DH_PASS'
                )]) {
                    sh '''
                        set +x
                        printf '%s' "$DH_PASS" | docker login \
                            -u "$DH_USER" --password-stdin
                        docker push "$IMAGE_NAME:$IMAGE_TAG"
                        docker push "$IMAGE_NAME:latest"
                    '''
                }
            }
        }

        stage('14 - Deployment Approval') {
            steps {
                timeout(time: 30, unit: 'MINUTES') {
                    input message: "Deploy ${IMAGE_NAME}:${IMAGE_TAG} to the student-management Kubernetes cluster?",
                          ok: 'Approve Deployment'
                }
            }
        }

        stage('15 - Deploy to Kubernetes') {
            steps {
                sh '''
                    set -eu
                    export KUBECONFIG=/etc/rancher/k3s/k3s.yaml

                    echo "Deploying image: $IMAGE_NAME:$IMAGE_TAG"

                    sed -E "s|^([[:space:]]*image:[[:space:]]*)medaligdira/student-management:[^[:space:]]+|\\1${IMAGE_NAME}:${IMAGE_TAG}|" k8s/app.yaml | kubectl apply -f -
                '''
            }
        }

        stage('16 - Deployment Verification') {
            steps {
                sh '''
                    export KUBECONFIG=/etc/rancher/k3s/k3s.yaml

                    kubectl rollout status deployment/student-management \
                        -n student-management \
                        --timeout=180s

                    kubectl get pods -n student-management
                    kubectl get deployment student-management \
                        -n student-management
                '''
            }
        }
    }

    post {
        always {
            sh 'docker logout || true'
            sh 'rm -f settings-jenkins.xml'

            archiveArtifacts artifacts: 'gitleaks.json,target/dependency-check-report.html,target/dependency-check-report.json,trivy-image.json,trivy-config.json', allowEmptyArchive: true, fingerprint: true
        }

        success {
            archiveArtifacts artifacts: 'target/*.jar',
                             allowEmptyArchive: true,
                             fingerprint: true
            echo 'Pipeline succeeded: security checks passed and deployment stages completed.'
        }

        failure {
            echo 'Pipeline failed: inspect the stage logs and archived security reports.'
        }
    }
}
