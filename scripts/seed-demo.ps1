$ErrorActionPreference = 'Stop'
Set-StrictMode -Version Latest

$repositoryRoot = Split-Path -Parent $PSScriptRoot
$envPath = Join-Path $repositoryRoot '.env'
if (-not (Test-Path $envPath)) {
    throw 'Fichier .env introuvable. Copiez .env.example vers .env et renseignez les secrets localement.'
}

$configuration = @{}
Get-Content $envPath | ForEach-Object {
    if ($_ -match '^\s*([^#=]+?)\s*=\s*(.*?)\s*$') {
        $key = $matches[1].Trim()
        $value = $matches[2].Trim()
        if ($value.Length -ge 2 -and
            (($value.StartsWith('"') -and $value.EndsWith('"')) -or
                ($value.StartsWith("'") -and $value.EndsWith("'")))) {
            $value = $value.Substring(1, $value.Length - 2)
        }
        $configuration[$key] = $value
    }
}

$databaseMode = if ($configuration.ContainsKey('DATABASE_MODE') -and $configuration['DATABASE_MODE']) {
    $configuration['DATABASE_MODE'].ToLowerInvariant()
} else {
    'local'
}
if ($databaseMode -notin @('local', 'neon')) {
    throw 'DATABASE_MODE doit etre local ou neon.'
}

$requiredKeys = @(
        'DEMO_SEED_CONFIRM',
        'DEMO_SEED_PASSWORD',
        'CAMPUS_BOOTSTRAP_ADMIN_EMAIL',
        'CAMPUS_BOOTSTRAP_ADMIN_PASSWORD'
)
if ($databaseMode -eq 'neon') {
    $requiredKeys += @('NEON_DB_HOST', 'NEON_DB_USERNAME', 'NEON_DB_PASSWORD', 'NEON_CREDENTIAL_ROTATED')
}
foreach ($key in $requiredKeys) {
    if (-not $configuration.ContainsKey($key) -or [string]::IsNullOrWhiteSpace($configuration[$key])) {
        throw "La variable $key doit etre renseignee dans .env avant le seed."
    }
}

if ($databaseMode -eq 'neon' -and $configuration['NEON_CREDENTIAL_ROTATED'] -ne 'YES') {
    throw 'Renouvelez le mot de passe Neon expose puis confirmez-le avec NEON_CREDENTIAL_ROTATED=YES.'
}
if ($configuration['DEMO_SEED_CONFIRM'] -ne 'SEED_DEMO_DATA') {
    throw 'Pour autoriser les ecritures de demonstration, definissez DEMO_SEED_CONFIRM=SEED_DEMO_DATA.'
}
if ($configuration['DEMO_SEED_PASSWORD'].Length -lt 12 -or
    $configuration['DEMO_SEED_PASSWORD'] -notmatch '[A-Z]' -or
    $configuration['DEMO_SEED_PASSWORD'] -notmatch '[a-z]' -or
    $configuration['DEMO_SEED_PASSWORD'] -notmatch '\d' -or
    $configuration['DEMO_SEED_PASSWORD'] -notmatch '[^A-Za-z0-9]') {
    throw 'DEMO_SEED_PASSWORD doit respecter la politique de mot de passe (12 caracteres, majuscule, minuscule, chiffre et symbole).'
}

$port = if ($configuration.ContainsKey('GATEWAY_PORT') -and $configuration['GATEWAY_PORT']) {
    $configuration['GATEWAY_PORT']
} else {
    '8080'
}
$gatewayBase = if ($configuration.ContainsKey('CAMPUS_SEED_API_BASE') -and $configuration['CAMPUS_SEED_API_BASE']) {
    $configuration['CAMPUS_SEED_API_BASE'].TrimEnd('/')
} else {
    "http://localhost:$port"
}
$apiBase = "$gatewayBase/api/v1"

function Invoke-CampusApi {
    param(
        [Parameter(Mandatory = $true)][string]$Method,
        [Parameter(Mandatory = $true)][string]$Path,
        [string]$AccessToken,
        [object]$Body
    )

    $headers = @{ Accept = 'application/json' }
    if ($AccessToken) {
        $headers.Authorization = "Bearer $AccessToken"
    }
    $parameters = @{
        Uri         = "$apiBase$Path"
        Method      = $Method
        Headers     = $headers
        ErrorAction = 'Stop'
    }
    if ($PSBoundParameters.ContainsKey('Body')) {
        $parameters.ContentType = 'application/json'
        $parameters.Body = ConvertTo-Json -InputObject $Body -Depth 10 -Compress
    }
    try {
        return Invoke-RestMethod @parameters
    } catch {
        $status = Get-HttpStatusCode -ErrorRecord $_
        $responseBody = ''
        if ($null -ne $_.Exception.Response) {
            try {
                $stream = $_.Exception.Response.GetResponseStream()
                if ($null -ne $stream) {
                    $reader = New-Object System.IO.StreamReader($stream)
                    $responseBody = $reader.ReadToEnd()
                }
            } catch {}
        }
        throw "Campus API $Method $Path a retourne HTTP $status : $responseBody"
    }
}

function Get-HttpStatusCode {
    param([System.Management.Automation.ErrorRecord]$ErrorRecord)
    $response = $ErrorRecord.Exception.Response
    if ($null -ne $response -and $null -ne $response.StatusCode) {
        return [int]$response.StatusCode
    }
    return 0
}

function Get-OptionalResource {
    param([string]$Path, [string]$AccessToken)
    try {
        return Invoke-CampusApi -Method 'GET' -Path $Path -AccessToken $AccessToken
    } catch {
        if ((Get-HttpStatusCode -ErrorRecord $_) -eq 404) {
            return $null
        }
        throw
    }
}

function Find-Resource {
    param([object]$Items, [string]$Property, [object]$Value)

    foreach ($item in @($Items)) {
        if ($null -eq $item) {
            continue
        }
        $itemProperty = $item.PSObject.Properties[$Property]
        if ($null -ne $itemProperty -and $itemProperty.Value -eq $Value) {
            return $item
        }
    }
    return $null
}

function Get-AccessToken {
    param([string]$Email, [string]$Password)
    $tokens = Invoke-CampusApi -Method 'POST' -Path '/auth/login' -Body @{
        email    = $Email
        password = $Password
    }
    return $tokens.accessToken
}

function Ensure-DemoAccount {
    param(
        [string]$Email,
        [string]$FullName,
        [string]$Role,
        [string]$AdminToken,
        [object[]]$ExistingUsers
    )

    $account = Find-Resource -Items $ExistingUsers -Property 'email' -Value $Email
    if ($null -ne $account -and $account.role -ne $Role) {
        throw "Le compte de demonstration $Email existe avec un role different."
    }
    if ($null -eq $account) {
        Invoke-CampusApi -Method 'POST' -Path '/users/admin' -AccessToken $AdminToken -Body @{
            email    = $Email
            fullName = $FullName
            password = $configuration['DEMO_SEED_PASSWORD']
            role     = $Role
        } | Out-Null
    }
    $token = Get-AccessToken -Email $Email -Password $configuration['DEMO_SEED_PASSWORD']
    if ([string]::IsNullOrWhiteSpace($token)) {
        throw "La connexion du compte de demonstration $Email a echoue."
    }
    return $token
}

function Wait-ForProfile {
    param([string]$Path, [string]$AccessToken, [string]$Label)
    for ($attempt = 0; $attempt -lt 30; $attempt++) {
        $profile = Get-OptionalResource -Path $Path -AccessToken $AccessToken
        if ($null -ne $profile) {
            return $profile
        }
        Start-Sleep -Seconds 2
    }
    throw "Le profil $Label n'a pas ete cree par le consommateur Kafka. Verifiez les logs Kafka et du service."
}

function Wait-ForNotification {
    param([string]$AccessToken, [string]$Title)
    for ($attempt = 0; $attempt -lt 30; $attempt++) {
        $page = Invoke-CampusApi -Method 'GET' -Path '/notifications?page=0&size=100' -AccessToken $AccessToken
        $found = Find-Resource -Items $page.content -Property 'title' -Value $Title
        if ($null -ne $found) {
            return $found
        }
        Start-Sleep -Seconds 2
    }
    throw "La notification '$Title' n'a pas ete recue. Verifiez le consommateur du notification-service."
}

$health = Invoke-RestMethod -Uri "$gatewayBase/actuator/health" -Method 'GET' -ErrorAction Stop
if ($health.status -ne 'UP') {
    throw "La gateway ou les services ne sont pas prets."
}

$adminToken = Get-AccessToken -Email $configuration['CAMPUS_BOOTSTRAP_ADMIN_EMAIL'] `
    -Password $configuration['CAMPUS_BOOTSTRAP_ADMIN_PASSWORD']
$userPage = Invoke-CampusApi -Method 'GET' -Path '/users/admin?page=0&size=100' -AccessToken $adminToken
$existingUsers = @($userPage.content)

$demoAdminEmail = 'admin.ensas@uca.ac.ma'
$teacherEmail = 'prof.aitlahcen@uca.ac.ma'
$studentEmail = 'aya.ennaji@uca.ac.ma'
$demoAdminToken = Ensure-DemoAccount -Email $demoAdminEmail -FullName 'Administrateur Demo' `
    -Role 'ADMIN' -AdminToken $adminToken -ExistingUsers $existingUsers
$teacherToken = Ensure-DemoAccount -Email $teacherEmail -FullName 'Pr. Mohamed Ait Lahcen' `
    -Role 'ENSEIGNANT' -AdminToken $adminToken -ExistingUsers $existingUsers
$studentToken = Ensure-DemoAccount -Email $studentEmail -FullName 'Aya Ennaji' `
    -Role 'ETUDIANT' -AdminToken $adminToken -ExistingUsers $existingUsers

$departments = Invoke-CampusApi -Method 'GET' -Path '/departments' -AccessToken $adminToken
$department = Find-Resource -Items $departments -Property 'code' -Value 'GI'
if ($null -eq $department) {
    $department = Invoke-CampusApi -Method 'POST' -Path '/departments' -AccessToken $adminToken -Body @{
        code   = 'GI'
        name   = 'Génie Informatique'
        active = $true
    }
}

$buildings = Invoke-CampusApi -Method 'GET' -Path '/buildings' -AccessToken $adminToken
$building = Find-Resource -Items $buildings -Property 'code' -Value 'ENSAS-A'
if ($null -eq $building) {
    $building = Invoke-CampusApi -Method 'POST' -Path '/buildings' -AccessToken $adminToken -Body @{
        code    = 'ENSAS-A'
        name    = 'Bâtiment A - ENSA Safi'
        address = 'Route Sidi Bouzid, Safi'
    }
}

$rooms = Invoke-CampusApi -Method 'GET' -Path '/rooms' -AccessToken $adminToken
$room = Find-Resource -Items $rooms -Property 'code' -Value 'A12'
if ($null -eq $room) {
    $room = Invoke-CampusApi -Method 'POST' -Path '/rooms' -AccessToken $adminToken -Body @{
        buildingId = $building.id
        code       = 'A12'
        name       = 'Salle A12'
        capacity   = 30
        type       = 'CLASSROOM'
    }
}

$studentProfile = Wait-ForProfile -Path '/students/me' -AccessToken $studentToken -Label 'etudiant'
$teacherId = $null
for ($attempt = 0; $attempt -lt 30; $attempt++) {
    $teacherPage = Invoke-CampusApi -Method 'GET' -Path '/teachers?page=0&size=100' -AccessToken $adminToken
    $teacher = Find-Resource -Items $teacherPage.content -Property 'email' -Value $teacherEmail
    $teacherId = if ($null -ne $teacher) { $teacher.userId } else { $null }
    if (-not [string]::IsNullOrWhiteSpace($teacherId)) {
        break
    }
    Start-Sleep -Seconds 2
}
if ([string]::IsNullOrWhiteSpace($teacherId)) {
    throw "Le profil enseignant cree par Kafka est introuvable."
}
$studentProfile = Invoke-CampusApi -Method 'PUT' -Path "/students/$($studentProfile.userId)" `
    -AccessToken $adminToken -Body @{
        fullName     = 'Aya Ennaji'
        departmentId = $department.id
        yearOfStudy  = 2
        status       = 'ACTIVE'
    }

$courses = Invoke-CampusApi -Method 'GET' -Path '/courses?page=0&size=100' -AccessToken $adminToken
$course = Find-Resource -Items $courses.content -Property 'code' -Value 'GI-AR203'
if ($null -eq $course) {
    $course = Invoke-CampusApi -Method 'POST' -Path '/courses' -AccessToken $adminToken -Body @{
        code           = 'GI-AR203'
        title          = 'Architecture Répartie JEE'
        description    = 'Microservices Spring Boot, REST, Kafka, sécurité JWT et déploiement Docker.'
        departmentCode = 'GI'
        studyYear      = 2
        teacherId      = $teacherId
    }
}

$studentId = $studentProfile.userId
$from = [Uri]::EscapeDataString([DateTimeOffset]::UtcNow.ToString('o'))
$sessions = Invoke-CampusApi -Method 'GET' -Path "/timetable?from=$from" -AccessToken $studentToken
if ($null -eq (Find-Resource -Items $sessions -Property 'courseId' -Value $course.id)) {
    $sessionStart = [DateTimeOffset]::UtcNow.AddDays(2)
    Invoke-CampusApi -Method 'POST' -Path '/timetable' -AccessToken $adminToken -Body @{
        courseId = $course.id
        roomId   = $room.id
        startsAt = $sessionStart.ToString('o')
        endsAt   = $sessionStart.AddHours(1).ToString('o')
    } | Out-Null
}

$studentEnrollments = Invoke-CampusApi -Method 'GET' -Path '/enrollments/me' -AccessToken $studentToken
$enrollment = Find-Resource -Items $studentEnrollments -Property 'courseId' -Value $course.id
if ($null -eq $enrollment) {
    $enrollment = Invoke-CampusApi -Method 'POST' -Path '/enrollments' -AccessToken $studentToken -Body @{
        courseId = $course.id
    }
}
if ($enrollment.status -eq 'REQUESTED') {
    $enrollment = Invoke-CampusApi -Method 'PATCH' -Path "/enrollments/$($enrollment.id)" `
        -AccessToken $teacherToken -Body @{ approved = $true }
}
if ($enrollment.status -ne 'ENROLLED') {
    throw "L'inscription demo est refusee ; le script ne la modifie pas automatiquement."
}
Invoke-CampusApi -Method 'PUT' -Path '/grades' -AccessToken $teacherToken -Body @{
    courseId = $course.id
    studentId = $studentId
    score = 16.5
    feedback = 'Très bon travail sur les microservices.'
} | Out-Null

$announcementTitle = 'TP Architecture Répartie JEE'
$studentNotifications = Invoke-CampusApi -Method 'GET' -Path '/notifications?page=0&size=100' `
    -AccessToken $studentToken
if ($null -eq (Find-Resource -Items $studentNotifications.content -Property 'title' -Value $announcementTitle)) {
    Invoke-CampusApi -Method 'POST' -Path "/courses/$($course.id)/announcements" -AccessToken $teacherToken -Body @{
        title   = $announcementTitle
        message = 'Le prochain TP portera sur Kafka, les contrats d’événements et l’idempotence.'
    } | Out-Null
}

$eventTitle = 'Journées de l’innovation ENSA Safi'
$events = Invoke-CampusApi -Method 'GET' -Path '/events?page=0&size=100' -AccessToken $adminToken
$campusEvent = Find-Resource -Items $events.content -Property 'title' -Value $eventTitle
if ($null -eq $campusEvent) {
    $eventStart = [DateTimeOffset]::UtcNow.AddDays(7)
    $campusEvent = Invoke-CampusApi -Method 'POST' -Path '/events' -AccessToken $adminToken -Body @{
        title       = $eventTitle
        description = 'Rencontres autour des projets étudiants, du développement logiciel et de l’industrie.'
        location    = 'ENSA Safi - Bâtiment A'
        startsAt    = $eventStart.ToString('o')
        endsAt      = $eventStart.AddHours(2).ToString('o')
        capacity    = 30
    }
}
if ($campusEvent.status -eq 'DRAFT') {
    $campusEvent = Invoke-CampusApi -Method 'POST' -Path "/events/$($campusEvent.id)/publish" `
        -AccessToken $adminToken
}
$registration = Get-OptionalResource -Path "/events/$($campusEvent.id)/registrations/me" -AccessToken $studentToken
if ($null -eq $registration) {
    Invoke-CampusApi -Method 'POST' -Path "/events/$($campusEvent.id)/registrations" `
        -AccessToken $studentToken | Out-Null
}

$reservationPurpose = 'Travail de projet Génie Informatique'
$reservations = Invoke-CampusApi -Method 'GET' -Path '/reservations/me' -AccessToken $studentToken
$reservation = Find-Resource -Items $reservations -Property 'purpose' -Value $reservationPurpose
if ($null -eq $reservation) {
    $reservationStart = [DateTimeOffset]::UtcNow.AddDays(3)
    $reservation = Invoke-CampusApi -Method 'POST' -Path '/reservations' -AccessToken $studentToken -Body @{
        roomId   = $room.id
        purpose  = $reservationPurpose
        startsAt = $reservationStart.ToString('o')
        endsAt   = $reservationStart.AddHours(1).ToString('o')
    }
}
if ($reservation.status -eq 'REQUESTED') {
    Invoke-CampusApi -Method 'PUT' -Path "/reservations/$($reservation.id)/decision" `
        -AccessToken $adminToken -Body @{
            approved = $true
            note     = 'Approuvee pour la demonstration.'
        } | Out-Null
}

$null = Wait-ForNotification -AccessToken $studentToken -Title 'Bienvenue sur Smart Campus'
$null = Wait-ForNotification -AccessToken $teacherToken -Title 'Bienvenue sur Smart Campus'
$null = Wait-ForNotification -AccessToken $demoAdminToken -Title 'Bienvenue sur Smart Campus'
$null = Wait-ForNotification -AccessToken $studentToken -Title $announcementTitle

Write-Output 'Seed de demonstration termine (3 roles, filiere, salle, cours, seance, inscription, note, annonce, evenement, reservation et notifications).'
Write-Output 'Comptes ENSA Safi demo : admin.ensas@uca.ac.ma, prof.aitlahcen@uca.ac.ma, aya.ennaji@uca.ac.ma.'
Write-Output 'Le mot de passe n''est pas affiche ; il est defini localement par DEMO_SEED_PASSWORD.'
