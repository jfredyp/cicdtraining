// Pipeline CD con Jenkins: mismo destino que el workflow de GitHub Actions.
// clonar → build imagen (linux/amd64) → smoke test → push a Artifact Registry
// → deploy a Cloud Run → verificación del servicio publicado.
pipeline {
    agent any

    parameters {
        string(name: 'PROJECT_ID', defaultValue: 'cicdtraining-jfredyp', description: 'Proyecto de Google Cloud')
        string(name: 'REGION', defaultValue: 'us-central1', description: 'Región de Cloud Run y Artifact Registry')
        string(name: 'SERVICE_NAME', defaultValue: 'mi-app', description: 'Servicio de Cloud Run')
    }

    environment {
        REGISTRY = "${params.REGION}-docker.pkg.dev"
        IMAGE = "${REGISTRY}/${params.PROJECT_ID}/mi-app/mi-app"
        TAG = "jenkins-${env.BUILD_NUMBER}-${env.GIT_COMMIT?.take(7) ?: 'local'}"
        SMOKE = "smoke-cicdtraining-${env.BUILD_NUMBER}"
        // Copia de trabajo de la configuración de gcloud y de Docker (no se tocan las del host)
        CLOUDSDK_CONFIG = "${env.WORKSPACE}/.gcloud"
        DOCKER_CONFIG = "${env.WORKSPACE}/.docker"
    }

    options {
        timestamps()
        disableConcurrentBuilds()
        timeout(time: 30, unit: 'MINUTES')
    }

    stages {
        stage('Checkout') {
            steps {
                checkout scm
                sh 'git log -1 --oneline'
            }
        }

        stage('Credenciales GCP') {
            steps {
                // /gcloud-host es la sesión de gcloud del equipo, montada solo lectura en el contenedor
                sh '''
                    rm -rf "$CLOUDSDK_CONFIG" && mkdir -p "$CLOUDSDK_CONFIG" "$DOCKER_CONFIG"
                    cp -R /gcloud-host/. "$CLOUDSDK_CONFIG"/
                    gcloud config set project "$PROJECT_ID" --quiet
                    gcloud auth list --filter=status:ACTIVE --format="value(account)"
                '''
            }
        }

        stage('Build imagen') {
            steps {
                sh 'docker build --platform linux/amd64 -t "$IMAGE:$TAG" .'
            }
        }

        stage('Smoke test') {
            steps {
                sh '''
                    docker run -d --platform linux/amd64 --name "$SMOKE" "$IMAGE:$TAG"
                    for i in $(seq 1 30); do
                      if docker exec "$SMOKE" node -e "fetch('http://localhost:8080/').then(r=>r.json()).then(j=>{console.log(JSON.stringify(j));process.exit(j.status==='ok'?0:1)}).catch(()=>process.exit(1))"; then
                        exit 0
                      fi
                      sleep 2
                    done
                    docker logs "$SMOKE"
                    exit 1
                '''
            }
        }

        stage('Push a Artifact Registry') {
            steps {
                sh '''
                    gcloud auth print-access-token | docker login -u oauth2accesstoken --password-stdin "https://$REGISTRY"
                    docker push "$IMAGE:$TAG"
                '''
            }
        }

        stage('Deploy a Cloud Run') {
            steps {
                sh '''
                    gcloud run deploy "$SERVICE_NAME" \
                      --image "$IMAGE:$TAG" \
                      --region "$REGION" \
                      --project "$PROJECT_ID" \
                      --quiet
                '''
            }
        }

        stage('Verificar servicio') {
            steps {
                sh '''
                    URL=$(gcloud run services describe "$SERVICE_NAME" --region "$REGION" --format="value(status.url)")
                    echo "Servicio: $URL"
                    curl -fsS --retry 5 --retry-delay 3 "$URL/"
                    echo
                    curl -fsS "$URL/api/work?ms=50"
                    echo
                '''
            }
        }
    }

    post {
        always {
            sh 'docker rm -f "$SMOKE" >/dev/null 2>&1 || true'
            sh 'docker logout "https://$REGISTRY" >/dev/null 2>&1 || true'
            sh 'rm -rf "$CLOUDSDK_CONFIG" "$DOCKER_CONFIG"'
        }
        success {
            echo "Desplegado ${IMAGE}:${TAG} en Cloud Run (${params.SERVICE_NAME})"
        }
    }
}
