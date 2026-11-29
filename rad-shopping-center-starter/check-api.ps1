param(
    [Parameter(Position = 0)]
    [ValidateSet("catalog", "orders", "concurrency", "idempotency", "load")]
    [string]$Mode = "catalog",
    [ValidateRange(1, 5)]
    [int]$Stage,
    [string]$BaseUrl = "http://localhost:9150",
    [switch]$Docker,
    [switch]$AllowWrites,
    [int]$Requests,
    [int]$Workers
)

$ErrorActionPreference = "Stop"
if ($PSBoundParameters.ContainsKey("Stage")) {
    if ($PSBoundParameters.ContainsKey("Mode")) {
        throw "Choose -Stage or a check name, not both."
    }
    $Mode = @{1 = "catalog"; 2 = "orders"; 3 = "concurrency"; 4 = "idempotency"; 5 = "load"}[$Stage]
}
if ($PSBoundParameters.ContainsKey("Requests") -and $Mode -notin @("concurrency", "idempotency", "load")) {
    throw "-Requests is only available for concurrency, idempotency, and load."
}
if ($PSBoundParameters.ContainsKey("Workers") -and $Mode -ne "load") {
    throw "-Workers is only available for load."
}
if ($AllowWrites -and $Mode -notin @("orders", "concurrency", "idempotency")) {
    throw "-AllowWrites is only available for order checks."
}
if ($Docker -and $PSBoundParameters.ContainsKey("BaseUrl")) {
    throw "Choose -Docker or -BaseUrl, not both."
}
if ($Docker) {
    $BaseUrl = "http://app:9150"
}
$uri = [Uri]$BaseUrl
$checkerUrl = $BaseUrl
if (-not $Docker -and $uri.Host -in @("localhost", "127.0.0.1", "::1", "[::1]")) {
    $builder = [UriBuilder]$uri
    $builder.Host = "host.docker.internal"
    $checkerUrl = $builder.Uri.AbsoluteUri.TrimEnd("/")
}

$checkArgs = @("--base-url", $checkerUrl, $Mode)
if ($AllowWrites) { $checkArgs += "--allow-writes" }
if ($PSBoundParameters.ContainsKey("Requests")) { $checkArgs += @("--requests", "$Requests") }
if ($PSBoundParameters.ContainsKey("Workers")) { $checkArgs += @("--workers", "$Workers") }
if ($Docker) {
    Write-Host "API target: Docker Compose app ($BaseUrl)"
} else {
    Write-Host "API target: $BaseUrl"
}
if ($checkerUrl -ne $BaseUrl) { Write-Host "Checker container connects via: $checkerUrl" }
Write-Host "Project directory (script): $PSScriptRoot"
Write-Host "Selected check: $Mode"
Write-Host "The running application's identity is not verified."
if ($AllowWrites) { Write-Host "WARNING: This check can create orders and consume stock." }
docker compose -f (Join-Path $PSScriptRoot "compose.yaml") --profile checks run --rm --no-deps checks @checkArgs
exit $LASTEXITCODE
