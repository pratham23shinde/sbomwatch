# Prints a fresh set of keys for one local session, as PowerShell lines to paste into each terminal.
# Nothing is written to disk. The keys change every time you run this.

function New-SbomKey {
    $bytes = New-Object byte[] 32
    $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
    return [Convert]::ToBase64String($bytes).TrimEnd('=').Replace('+', '-').Replace('/', '_')
}

Write-Output "`$env:SBOMWATCH_VIEWER_KEY = '$(New-SbomKey)'"
Write-Output "`$env:SBOMWATCH_WRITER_KEY = '$(New-SbomKey)'"
Write-Output "`$env:SBOMWATCH_INTERNAL_KEY = '$(New-SbomKey)'"
