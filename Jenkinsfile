<<<<<<< HEAD
pipeline {
    agent any

    options {
        skipDefaultCheckout(true)
        timestamps()
    }

    stages {
        stage('Checkout') {
            steps {
                checkout scm
            }
        }

        stage('Test dan Package') {
            steps {
                sh './mvnw --batch-mode clean verify'
            }
        }
    }

    post {
        always {
            junit testResults: 'target/surefire-reports/*.xml', allowEmptyResults: true
        }
        success {
            archiveArtifacts artifacts: 'target/eventcraft-ai-1.0.0.jar', fingerprint: true
        }
    }
}
=======
pipeline {
    agent any

    options {
        skipDefaultCheckout(true)
        timestamps()
    }

    stages {
        stage('Checkout') {
            steps {
                checkout scm
            }
        }

        stage('Test dan Package') {
            steps {
                sh './mvnw --batch-mode clean verify'
            }
        }
    }

    post {
        always {
            junit testResults: 'target/surefire-reports/*.xml', allowEmptyResults: true
        }
        success {
            archiveArtifacts artifacts: 'target/eventcraft-ai-1.0.0.jar', fingerprint: true
        }
    }
}
>>>>>>> 9929a62a5e120d3671ecc882dc444cfce8c455b0
