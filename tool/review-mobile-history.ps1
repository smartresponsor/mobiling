param([string]$Base='origin/master',[string]$Candidate='origin/checkpoint/windows-native-20261213')
$ErrorActionPreference='Stop'
foreach($ref in @($Base,$Candidate)){
  if($ref -notmatch '^[a-zA-Z0-9][a-zA-Z0-9_./-]*$'){throw 'Invalid revision'}
  git rev-parse --verify "$ref^{commit}"
  if($LASTEXITCODE -ne 0){throw "Missing revision $ref"}
}
git rev-list --left-right --count "$Base...$Candidate"
git log --cherry-pick --right-only --oneline "$Base...$Candidate"
git diff --stat $Base $Candidate -- . ':(exclude)**/node_modules/**' ':(exclude)**/dist/**'
git merge-tree --write-tree $Base $Candidate
exit $LASTEXITCODE
