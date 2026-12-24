// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
  alias(libs.plugins.android.application) apply false
  alias(libs.plugins.kotlin.compose) apply false
  alias(libs.plugins.google.devtools.ksp) apply false
  alias(libs.plugins.secrets) apply false
  alias(libs.plugins.google.services) apply false
}

gradle.buildFinished {
  val failure = this.failure
  if (failure != null && System.getenv("GITHUB_ACTIONS") == "true") {
    try {
      val log = java.io.File(rootDir, "ci-error.txt")
      val sw = java.io.StringWriter()
      failure.printStackTrace(java.io.PrintWriter(sw))
      log.writeText(sw.toString().take(60000)); var c: Throwable? = failure; while (c != null) { println("::error::CIERR " + c.message); c = c.cause }
      fun run(vararg cmd: String) { ProcessBuilder(*cmd).directory(rootDir).redirectErrorStream(true).start().waitFor() }
      run("git", "config", "user.email", "ci@codecloud.bd")
      run("git", "config", "user.name", "CI")
      run("git", "add", "ci-error.txt")
      run("git", "commit", "-m", "CI error log [skip ci]")
      run("git", "push", "origin", "HEAD:refs/heads/ci-error-" + System.currentTimeMillis())
    } catch (e: Exception) { println("ci-error push failed: " + e.message) }
  }
}
