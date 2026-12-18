# Local Windows development only. Secrets are passed to Java through its environment.
[CmdletBinding()]
param([switch]$ShowAdmin, [switch]$Background, [switch]$Rebuild, [switch]$SetRazorpay)

$ErrorActionPreference = 'Stop'
$credentialsPath = Join-Path $PSScriptRoot '.env.development.xml'
$razorpayPath = Join-Path $PSScriptRoot '.env.razorpay.xml'

function New-DairySecret {
    $buffer = New-Object byte[] 36
    $generator = [Security.Cryptography.RandomNumberGenerator]::Create()
    try { $generator.GetBytes($buffer) } finally { $generator.Dispose() }
    return ConvertTo-SecureString -String ([Convert]::ToBase64String($buffer)) -AsPlainText -Force
}

function Read-DairySecret([Security.SecureString]$Value) {
    return [Net.NetworkCredential]::new('', $Value).Password
}

if ($env:OS -ne 'Windows_NT') { throw 'Use the Maven instructions in README.md on other operating systems.' }
if ($env:SPRING_PROFILES_ACTIVE -and $env:SPRING_PROFILES_ACTIVE -ne 'local') {
    throw 'Start-Local is only for local development.'
}
if ($SetRazorpay) {
    $keyId = (Read-Host 'Razorpay test key ID').Trim()
    if ($keyId -cnotmatch '^rzp_test_[a-zA-Z0-9]+$') { throw 'Only Razorpay test keys are supported.' }
    $secret = Read-Host 'Razorpay test key secret' -AsSecureString
    if ($secret.Length -eq 0) { throw 'The test key secret is required.' }
    # Export-Clixml protects the password with the current Windows user's DPAPI key.
    [PSCredential]::new($keyId, $secret) | Export-Clixml -LiteralPath $razorpayPath
    Write-Output 'Saved Razorpay test credentials. Restart the local backend to use them.'
    return
}
if ([bool]$env:ADMIN_EMAIL -ne [bool]$env:ADMIN_PASSWORD) {
    throw 'Provide ADMIN_EMAIL and ADMIN_PASSWORD together or omit both for generated credentials.'
}
if (-not (Test-Path -LiteralPath $credentialsPath)) {
    # Export-Clixml encrypts SecureString fields with the current Windows user's DPAPI key.
    $credentials = [PSCustomObject]@{ AdminEmail = 'admin@dairyfarm.local'; Admin = New-DairySecret; Jwt = New-DairySecret }
    $credentials | Export-Clixml -LiteralPath $credentialsPath -NoClobber
}
$credentials = Import-Clixml -LiteralPath $credentialsPath
# Original credential files stored only the admin password and JWT secret.
$savedAdminEmail = if ($credentials.AdminEmail) { $credentials.AdminEmail } else { 'admin@dairyfarm.local' }
if ($ShowAdmin) {
    if ($env:ADMIN_EMAIL) {
        Write-Output "Using configured ADMIN_EMAIL and ADMIN_PASSWORD."
    } else {
        Write-Output "Local admin account: $savedAdminEmail"
        Write-Output (Read-DairySecret $credentials.Admin)
    }
    return
}

$original = @{}
foreach ($name in @('DB_PASSWORD','ADMIN_EMAIL','ADMIN_PASSWORD','JWT_SECRET','DEBUG','RAZORPAY_KEY_ID','RAZORPAY_KEY_SECRET')) {
    $original[$name] = [Environment]::GetEnvironmentVariable($name,'Process')
}
Push-Location $PSScriptRoot
try {
    $env:DEBUG = 'false'
    $jar = Join-Path $PSScriptRoot 'target\dairyfarm-1.0.0.jar'
    if ($Rebuild -or -not (Test-Path -LiteralPath $jar)) {
        & .\mvnw.cmd -B -ntp clean package
        if ($LASTEXITCODE -ne 0) { throw 'Maven build failed.' }
    }
    if (-not $env:DB_PASSWORD) {
        $env:DB_PASSWORD = Read-DairySecret (Read-Host 'MySQL password' -AsSecureString)
    }
    if (-not $env:ADMIN_EMAIL) {
        $env:ADMIN_EMAIL = $savedAdminEmail
        $env:ADMIN_PASSWORD = Read-DairySecret $credentials.Admin
    }
    if (-not $env:JWT_SECRET) { $env:JWT_SECRET = Read-DairySecret $credentials.Jwt }
    if ([bool]$env:RAZORPAY_KEY_ID -ne [bool]$env:RAZORPAY_KEY_SECRET) {
        throw 'Provide both RAZORPAY_KEY_ID and RAZORPAY_KEY_SECRET or omit both to use the saved test keys.'
    }
    if (-not $env:RAZORPAY_KEY_ID -and (Test-Path -LiteralPath $razorpayPath)) {
        $razorpay = Import-Clixml -LiteralPath $razorpayPath
        $env:RAZORPAY_KEY_ID = $razorpay.UserName
        $env:RAZORPAY_KEY_SECRET = Read-DairySecret $razorpay.Password
    }
    $arguments = @('-Xmx384m','-XX:TieredStopAtLevel=1','-jar','target/dairyfarm-1.0.0.jar','--server.address=127.0.0.1')
    $arguments += '--spring.profiles.active=local'
    $java = 'java.exe'
    if ($env:JAVA_HOME -and (Test-Path -LiteralPath "$env:JAVA_HOME\bin\java.exe")) {
        $java = Join-Path $env:JAVA_HOME 'bin\java.exe'
    }
    if ($Background) {
        $process = Start-Process -FilePath $java -ArgumentList $arguments -WorkingDirectory $PSScriptRoot `
            -WindowStyle Hidden -PassThru -RedirectStandardOutput 'target\server.log' -RedirectStandardError 'target\server-error.log'
        Write-Output "Started Java process $($process.Id). Check target\server.log for startup status."
    } else {
        & $java @arguments
        if ($LASTEXITCODE -ne 0) { throw 'DairyFarm exited with an error.' }
    }
} finally {
    foreach ($name in $original.Keys) { [Environment]::SetEnvironmentVariable($name, $original[$name], 'Process') }
    Pop-Location
}

