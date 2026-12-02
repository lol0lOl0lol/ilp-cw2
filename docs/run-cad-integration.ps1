param(
    [Parameter(Mandatory = $true)][string]$EvidenceDirectory,
    [Parameter(Mandatory = $true)][ValidateNotNullOrEmpty()][string]$TestSelector,
    [ValidateSet('functional', 'coverage', 'timing')][string]$RunMode = 'functional'
)

$ErrorActionPreference = 'Stop'
$taskProjectRoot = Split-Path -Parent $PSScriptRoot
$taskEvidenceRoot = [IO.Path]::GetFullPath($EvidenceDirectory)
$taskAllowedEvidenceRoot = Join-Path $taskProjectRoot 'docs\test-results'
if (-not $taskEvidenceRoot.StartsWith($taskAllowedEvidenceRoot + [IO.Path]::DirectorySeparatorChar,
        [StringComparison]::OrdinalIgnoreCase)) {
    throw 'Use a new run directory under docs/test-results; baseline is protected.'
}
if (Test-Path -LiteralPath $taskEvidenceRoot) {
    throw 'Use a fresh evidence directory; existing records are not overwritten.'
}
New-Item -ItemType Directory -Path $taskEvidenceRoot -Force | Out-Null
$taskScript = Get-Content -Raw -LiteralPath (Join-Path $PSScriptRoot 'run-selected-in-container.sh')
[IO.File]::WriteAllText((Join-Path $taskEvidenceRoot 'run-in-container.sh'),
    $taskScript.Replace("`r`n", "`n"), [Text.UTF8Encoding]::new($false))
@{ testSelector = $TestSelector; runMode = $RunMode; recordedUtc = [DateTime]::UtcNow.ToString('o') } | ConvertTo-Json |
    Set-Content -LiteralPath (Join-Path $taskEvidenceRoot 'test-selection.json') -Encoding utf8
$taskSourceFiles = @((Get-Item -LiteralPath (Join-Path $taskProjectRoot 'pom.xml'))) +
    @(Get-ChildItem -LiteralPath (Join-Path $taskProjectRoot 'src') -Recurse -File)
$taskSourceManifest = @($taskSourceFiles | ForEach-Object {
    @{ path = $_.FullName.Substring($taskProjectRoot.Length + 1).Replace('\', '/');
       sha256 = (Get-FileHash -LiteralPath $_.FullName -Algorithm SHA256).Hash.ToLowerInvariant() }
})
$taskSourceManifest | ConvertTo-Json -Depth 4 |
    Set-Content -LiteralPath (Join-Path $taskEvidenceRoot 'source-manifest.json') -Encoding utf8
$taskId = [guid]::NewGuid().ToString('N').Substring(0, 8)
$taskNetwork = "st-cw2-cad-$taskId-network"
$taskLocalstack = "st-cw2-cad-$taskId-storage"
$taskCreatedNetwork = $false
$taskCreatedLocalstack = $false
$taskExit = 1
try {
    $taskMavenImage = (docker image inspect maven:3.9.9-eclipse-temurin-21 --format '{{.Id}}').Trim()
    $taskStorageImage = (docker image inspect localstack/localstack:3 --format '{{.Id}}').Trim()
    docker image inspect $taskMavenImage | Set-Content -LiteralPath (Join-Path $taskEvidenceRoot 'maven-image.json') -Encoding utf8
    docker image inspect $taskStorageImage | Set-Content -LiteralPath (Join-Path $taskEvidenceRoot 'localstack-image.json') -Encoding utf8
    docker version --format '{{json .}}' | Set-Content -LiteralPath (Join-Path $taskEvidenceRoot 'docker-environment.json') -Encoding utf8
    @{ network = $taskNetwork; storage = $taskLocalstack } | ConvertTo-Json |
        Set-Content -LiteralPath (Join-Path $taskEvidenceRoot 'resources.json') -Encoding utf8
    docker network create $taskNetwork
    if ($LASTEXITCODE -ne 0) { throw 'Could not create dedicated network.' }
    $taskCreatedNetwork = $true
    docker run -d --name $taskLocalstack --network $taskNetwork --network-alias localstack `
        -e SERVICES=s3,dynamodb -e AWS_DEFAULT_REGION=eu-central-1 -e DEFAULT_REGION=eu-central-1 $taskStorageImage
    if ($LASTEXITCODE -ne 0) { throw 'Could not start dedicated LocalStack.' }
    $taskCreatedLocalstack = $true
    $taskReady = $false
    for ($taskAttempt = 0; $taskAttempt -lt 30; $taskAttempt++) {
        $taskHealthRaw = docker exec $taskLocalstack curl -sf http://localhost:4566/_localstack/health
        if ($LASTEXITCODE -eq 0) {
            $taskHealth = $taskHealthRaw | ConvertFrom-Json
            if (($taskHealth.services.s3 -in @('available', 'running')) -and
                    ($taskHealth.services.dynamodb -in @('available', 'running'))) {
                $taskReady = $true
                $taskHealthRaw | Set-Content -LiteralPath (Join-Path $taskEvidenceRoot 'localstack-health.json') -Encoding utf8
                break
            }
        }
        Start-Sleep -Seconds 2
    }
    if (-not $taskReady) { throw 'LocalStack did not become ready.' }
    $taskDockerArgs = @('run', '--rm', '--name', "st-cw2-cad-$taskId-runner", '--network', $taskNetwork,
        '--env', 'ST_INTEGRATION_AWS_ENDPOINT=http://localstack:4566',
        '--env', 'AWS_EC2_METADATA_DISABLED=true',
        '--env', "ST_TEST_SELECTOR=$TestSelector", '--env', "ST_RUN_MODE=$RunMode",
        '--mount', "type=bind,source=$taskProjectRoot,target=/source,readonly",
        '--mount', "type=bind,source=$taskEvidenceRoot,target=/evidence",
        '--workdir', '/work', '--entrypoint', '/bin/sh', $taskMavenImage, '/evidence/run-in-container.sh')
    $taskDockerArgs | ConvertTo-Json | Set-Content -LiteralPath (Join-Path $taskEvidenceRoot 'docker-command.json') -Encoding utf8
    docker @taskDockerArgs
    $taskExit = $LASTEXITCODE
    Set-Content -LiteralPath (Join-Path $taskEvidenceRoot 'docker-exit-code.txt') -Value $taskExit -Encoding utf8
} finally {
    if ($taskCreatedLocalstack) {
        docker logs $taskLocalstack 2>&1 | Set-Content -LiteralPath (Join-Path $taskEvidenceRoot 'localstack-output.txt') -Encoding utf8
        docker rm -f $taskLocalstack
    }
    if ($taskCreatedNetwork) { docker network rm $taskNetwork }
}
Write-Output "Selected $RunMode run exit code: $taskExit"
exit $taskExit
