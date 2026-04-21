def call(Map config) {
    def branch = env.BRANCH_NAME?.trim()
    def isPR   = env.CHANGE_ID != null
    if (isPR || !(branch == 'develop' || branch == 'master' || branch?.startsWith('stage'))) {
        currentBuild.result      = 'NOT_BUILT'
        currentBuild.description = "Branch '${branch}' ignorada — no requiere pipeline"
        return
    }
    pipeline {
        agent any
        stages {
            stage('Set Environment') {
                steps {
                    script {
                        setEnvironment(config)
                    }
                }
            }
            stage('Checkout') {
                steps {
                    checkout scm
                }
            }
            stage('Build & Push Image') {
                steps {
                    script {
                        buildAndPushImage(config)
                    }
                }
            }
            stage('Tag Git') {
                when {
                    branch 'master'
                }
                steps {
                    script {
                        tagGitRelease(config)
                    }
                }
            }
            stage('Update GitOps Manifests') {
                steps {
                    script {
                        updateGitOpsManifest(config)
                    }
                }
            }
        }
        post {
            success {
                script {
                    echo """
                    ✔ Pipeline completado exitosamente
                    Servicio:  ${config.service}
                    Imagen:    ${config.imageName}:${env.IMAGE_TAG}
                    Ambiente:  ${env.BUILD_ENV}
                    Namespace: ${env.KUBE_NAMESPACE}
                    Manifiesto: ${env.MANIFEST_PATH}/deployment.yaml
                    """
                }
            }
            failure {
                echo "✘ Pipeline falló — revisa los logs para más detalles."
            }
            always {
                bat 'if exist gitops-repo rmdir /s /q gitops-repo'
            }
        }
    }
}