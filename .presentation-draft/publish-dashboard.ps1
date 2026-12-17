$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath 'E:\java project'
$env:GCM_INTERACTIVE = 'never'
$env:GIT_TERMINAL_PROMPT = '0'
$credentialLines = "protocol=https`nhost=github.com`nusername=sahnimilan21-cmyk`n`n" | & 'C:\Program Files\Git\mingw64\bin\git-credential-manager.exe' get
if ($LASTEXITCODE -ne 0) { throw 'GitHub credentials unavailable.' }
$credential = @{}
foreach ($line in $credentialLines) {
    $pair = $line.Split('=',2)
    if ($pair.Length -eq 2) { $credential[$pair[0]] = $pair[1] }
}
if (-not $credential.password) { throw 'GitHub credentials unavailable.' }
$headers = @{ Authorization = "Bearer $($credential.password)"; Accept = 'application/vnd.github+json'; 'User-Agent' = 'Placement-Project-Publish'; 'X-GitHub-Api-Version' = '2022-11-28' }
$api = 'https://api.github.com/repos/sahnimilan21-cmyk/Student-Placement-Eligibility-Checker'
function Invoke-ProjectApi($method, $url, $body) {
    if ($null -eq $body) { return Invoke-RestMethod -Method $method -Uri $url -Headers $headers }
    return Invoke-RestMethod -Method $method -Uri $url -Headers $headers -ContentType 'application/json' -Body ($body | ConvertTo-Json -Depth 12 -Compress)
}
$head = (git rev-parse HEAD).Trim()
$parent = (git rev-parse HEAD^).Trim()
$remote = Invoke-ProjectApi 'Get' "$api/git/ref/heads/master" $null
if ($remote.object.sha -ne $parent) { throw 'Remote branch changed. Stopping before publishing.' }
$parentCommit = Invoke-ProjectApi 'Get' "$api/git/commits/$parent" $null
$paths = @(git diff-tree --no-commit-id --name-only -r HEAD)
$entries = @()
foreach ($file in $paths) {
    $blobSha = (git rev-parse "HEAD:$file").Trim()
    $proc = [System.Diagnostics.Process]::new()
    $proc.StartInfo.FileName = 'git'
    $proc.StartInfo.Arguments = "cat-file blob $blobSha"
    $proc.StartInfo.UseShellExecute = $false
    $proc.StartInfo.RedirectStandardOutput = $true
    $null = $proc.Start()
    $memory = [System.IO.MemoryStream]::new()
    $proc.StandardOutput.BaseStream.CopyTo($memory)
    $proc.WaitForExit()
    if ($proc.ExitCode -ne 0) { throw "Cannot read committed file $file" }
    $blob = Invoke-ProjectApi 'Post' "$api/git/blobs" @{ content = [Convert]::ToBase64String($memory.ToArray()); encoding = 'base64' }
    $memory.Dispose()
    $proc.Dispose()
    if ($blob.sha -ne $blobSha) { throw "Blob mismatch for $file" }
    $entries += @{ path = $file; mode = '100644'; type = 'blob'; sha = $blob.sha }
}
$tree = Invoke-ProjectApi 'Post' "$api/git/trees" @{ base_tree = $parentCommit.tree.sha; tree = $entries }
$localTree = (git rev-parse 'HEAD^{tree}').Trim()
if ($tree.sha -ne $localTree) { throw 'Remote tree does not match local commit.' }
$commit = Invoke-ProjectApi 'Post' "$api/git/commits" @{ message = 'Add professional JDBC placement dashboard'; tree = $tree.sha; parents = @($parent) }
$null = Invoke-ProjectApi 'Patch' "$api/git/refs/heads/master" @{ sha = $commit.sha; force = $false }
$verified = Invoke-ProjectApi 'Get' "$api/git/ref/heads/master" $null
if ($verified.object.sha -ne $commit.sha) { throw 'Could not verify remote branch.' }
Write-Output "Published and verified GitHub commit $($commit.sha), matching local tree $localTree."
