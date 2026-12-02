// Configuración inicial del Jenkins local de laboratorio.
// - Sin autenticación: el puerto solo se publica en 127.0.0.1 (ver docker-compose.yml).
// - Crea el job "cicdtraining-cd" que lee el Jenkinsfile del repositorio.
import hudson.plugins.git.BranchSpec
import hudson.plugins.git.GitSCM
import hudson.security.AuthorizationStrategy
import hudson.security.SecurityRealm
import jenkins.model.Jenkins
import org.jenkinsci.plugins.workflow.cps.CpsScmFlowDefinition
import org.jenkinsci.plugins.workflow.job.WorkflowJob

def jenkins = Jenkins.get()
jenkins.setSecurityRealm(SecurityRealm.NO_AUTHENTICATION)
jenkins.setAuthorizationStrategy(new AuthorizationStrategy.Unsecured())
jenkins.setNumExecutors(2)
jenkins.save()

def repoUrl = System.getenv('CICD_REPO') ?: 'https://github.com/jfredyp/cicdtraining.git'

if (jenkins.getItem('cicdtraining-cd') == null) {
    def scm = new GitSCM(GitSCM.createRepoList(repoUrl, null),
                         [new BranchSpec('*/main')], null, null, [])
    def job = jenkins.createProject(WorkflowJob, 'cicdtraining-cd')
    job.setDescription('Pipeline CD de cicdtraining: clonar → build → smoke test → Artifact Registry → Cloud Run')
    job.setDefinition(new CpsScmFlowDefinition(scm, 'Jenkinsfile'))
    job.save()
}
