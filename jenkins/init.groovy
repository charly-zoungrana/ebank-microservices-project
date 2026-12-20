import jenkins.model.Jenkins
import hudson.security.HudsonPrivateSecurityRealm
import hudson.security.FullControlOnceLoggedInAuthorizationStrategy
import com.cloudbees.plugins.credentials.CredentialsScope
import com.cloudbees.plugins.credentials.SystemCredentialsProvider
import com.cloudbees.plugins.credentials.domains.Domain
import org.jenkinsci.plugins.plaincredentials.impl.StringCredentialsImpl
import hudson.util.Secret
import hudson.plugins.git.GitSCM
import hudson.plugins.git.BranchSpec
import org.jenkinsci.plugins.workflow.job.WorkflowJob
import org.jenkinsci.plugins.workflow.cps.CpsScmFlowDefinition

def jenkins = Jenkins.get()
def adminId = System.getenv('JENKINS_ADMIN_ID') ?: 'admin'
def adminPassword = System.getenv('JENKINS_ADMIN_PASSWORD') ?: 'admin-local-change-me'
if (!(jenkins.getSecurityRealm() instanceof HudsonPrivateSecurityRealm)) {
    def realm = new HudsonPrivateSecurityRealm(false)
    if (realm.getUser(adminId) == null) realm.createAccount(adminId, adminPassword)
    jenkins.setSecurityRealm(realm)
    def strategy = new FullControlOnceLoggedInAuthorizationStrategy()
    strategy.setAllowAnonymousRead(false)
    jenkins.setAuthorizationStrategy(strategy)
}

def store = SystemCredentialsProvider.getInstance().getStore()
def domain = Domain.global()
[
  'groq-api-key': System.getenv('GROQ_API_KEY'),
  'telegram-token': System.getenv('TELEGRAM_TOKEN'),
  'discord-token': System.getenv('DISCORD_TOKEN'),
  'telegram-mcp-token': System.getenv('TELEGRAM_MCP_TOKEN')
].each { id, secret ->
    def existing = store.getCredentials(domain).find { it.id == id }
    if (existing) store.removeCredentials(domain, existing)
    store.addCredentials(domain, new StringCredentialsImpl(CredentialsScope.GLOBAL, id, id, Secret.fromString(secret ?: '')))
}

def job = jenkins.getItem('suite-security-frontend')
if (job == null) job = jenkins.createProject(WorkflowJob, 'suite-security-frontend')
def scm = new GitSCM('file:///workspace/ebank')
scm.branches = [new BranchSpec('*/suite-security-frontend')]
job.definition = new CpsScmFlowDefinition(scm, 'Jenkinsfile')
job.save()
