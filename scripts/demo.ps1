param(
    [string]$ApiBaseUrl = 'http://localhost:8080/api/v1',
    [string]$FrontendUrl = 'http://localhost:5173',
    [string]$AdminUsername = 'admin',
    [string]$AdminPassword = 'admin123',
    [string]$OrganizerUsername = 'organizer',
    [string]$OrganizerPassword = 'organizer123',
    [string]$ParticipantUsername = 'user_10',
    [string]$ParticipantPassword = 'user123',
    [switch]$SkipOpenBrowser
)

$ErrorActionPreference = 'Stop'
$script:ApiBaseUrl = $ApiBaseUrl.TrimEnd('/')

function Write-DemoStep {
    param([string]$Message)
    Write-Host "`n▶ $Message" -ForegroundColor Cyan
}

function Invoke-DemoApi {
    param(
        [Parameter(Mandatory)][string]$Method,
        [Parameter(Mandatory)][string]$Path,
        [string]$Token,
        [object]$Body
    )

    $headers = @{}
    if ($Token) { $headers.Authorization = "Bearer $Token" }
    $request = @{
        Method      = $Method
        Uri         = "$script:ApiBaseUrl$Path"
        Headers     = $headers
        ErrorAction = 'Stop'
    }
    if ($null -ne $Body) {
        $request.ContentType = 'application/json; charset=utf-8'
        $request.Body = ConvertTo-Json -InputObject $Body -Depth 10 -Compress
    }

    try {
        $response = Invoke-RestMethod @request
        if ($null -ne $response.PSObject.Properties['data']) { return $response.data }
        return $response
    }
    catch {
        $detail = $_.Exception.Message
        $script:LastApiErrorBody = $_.ErrorDetails.Message
        if ($script:LastApiErrorBody) { $detail = $script:LastApiErrorBody }
        throw "API $Method $Path thất bại: $detail"
    }
}

function Get-DemoToken {
    param([string]$Username, [string]$Password)
    $result = Invoke-DemoApi -Method POST -Path '/auth/login' -Body @{
        username = $Username
        password = $Password
    }
    if (-not $result.accessToken) { throw "Đăng nhập '$Username' không trả về accessToken." }
    return [string]$result.accessToken
}

function Wait-ForEndpoint {
    param([string]$Uri, [int]$TimeoutSeconds = 5)
    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    do {
        try {
            $null = Invoke-WebRequest -Uri $Uri -Method Get -TimeoutSec 2 -ErrorAction Stop
            return $true
        }
        catch {
            Start-Sleep -Milliseconds 500
        }
    } while ((Get-Date) -lt $deadline)
    return $false
}

Write-Host 'QLSKDD · DEMO TỰ ĐỘNG' -ForegroundColor Yellow
Write-Host "API:      $script:ApiBaseUrl"
Write-Host "Frontend: $FrontendUrl"

if (-not (Wait-ForEndpoint -Uri "$script:ApiBaseUrl/events")) {
    throw "Không kết nối được backend tại $script:ApiBaseUrl. Hãy khởi chạy MySQL và backend với profile demo trước."
}
if (-not (Wait-ForEndpoint -Uri $FrontendUrl)) {
    throw "Không kết nối được frontend tại $FrontendUrl. Hãy chạy npm run dev trong thư mục frontend trước."
}

Write-DemoStep 'Đăng nhập và kiểm tra phân quyền theo vai trò'
$adminToken = Get-DemoToken -Username $AdminUsername -Password $AdminPassword
$organizerToken = Get-DemoToken -Username $OrganizerUsername -Password $OrganizerPassword
$participantToken = Get-DemoToken -Username $ParticipantUsername -Password $ParticipantPassword
Write-Host "✓ Đăng nhập thành công: $AdminUsername (quản trị), $OrganizerUsername (ban tổ chức), $ParticipantUsername (người tham dự)" -ForegroundColor Green

Write-DemoStep 'Tạo sự kiện mới, sức chứa 2 chỗ'
$categories = Invoke-DemoApi -Method GET -Path '/categories'
if (-not $categories -or $categories.Count -eq 0) { throw 'Chưa có loại sự kiện. Chạy backend với profile demo để nạp dữ liệu mẫu.' }
$category = $categories | Select-Object -First 1
$startAt = (Get-Date).AddDays(2).Date.AddHours(9)
$endAt = $startAt.AddHours(2)
$eventName = 'Demo tự động ' + (Get-Date -Format 'yyyyMMdd-HHmmss')
$event = Invoke-DemoApi -Method POST -Path '/events' -Token $organizerToken -Body @{
    name        = $eventName
    description = 'Sự kiện được tạo tự động để trình diễn luồng đăng ký và điểm danh.'
    location    = 'Phòng demo QLSKDD'
    capacity    = 2
    startAt     = $startAt.ToString('yyyy-MM-ddTHH:mm:ss')
    endAt       = $endAt.ToString('yyyy-MM-ddTHH:mm:ss')
    categoryId  = $category.id
}
Write-Host "✓ Đã tạo '$($event.name)' (ID: $($event.id), sức chứa: $($event.capacity))" -ForegroundColor Green

Write-DemoStep 'Người tham dự đăng ký và nhận mã vé QR'
$registration = Invoke-DemoApi -Method POST -Path '/registrations' -Token $participantToken -Body @{ eventId = $event.id }
if (-not $registration.code) { throw 'Đăng ký thành công nhưng API không trả mã vé.' }
Write-Host "✓ Đăng ký thành công · mã vé: $($registration.code)" -ForegroundColor Green

Write-DemoStep 'Quét mã vé, sau đó quét lại để minh họa chống điểm danh trùng'
$firstCheckIn = Invoke-DemoApi -Method POST -Path '/check-in/scan' -Token $organizerToken -Body @{
    code    = $registration.code
    eventId = $event.id
}
Write-Host "✓ Lần quét đầu: $($firstCheckIn.status) — $($firstCheckIn.message)" -ForegroundColor Green
try {
    $null = Invoke-DemoApi -Method POST -Path '/check-in/scan' -Token $organizerToken -Body @{
        code    = $registration.code
        eventId = $event.id
    }
    throw 'Lần quét thứ hai được chấp nhận; hệ thống không phát hiện điểm danh trùng.'
}
catch {
    $duplicateBody = $null
    try { $duplicateBody = $script:LastApiErrorBody | ConvertFrom-Json } catch { }
    if ($duplicateBody.errorCode -ne 'ALREADY_CHECKED_IN') { throw }
    Write-Host "✓ Lần quét thứ hai bị từ chối đúng cách: $($duplicateBody.errorCode) — $($duplicateBody.message)" -ForegroundColor Green
}

Write-DemoStep 'Đọc Dashboard và xuất báo cáo CSV'
$summary = Invoke-DemoApi -Method GET -Path '/dashboard/summary' -Token $adminToken
Write-Host "✓ Dashboard: $($summary.totalEvents) sự kiện · $($summary.totalRegistrations) lượt đăng ký · $($summary.totalCheckIns) lượt điểm danh"
$reportPath = Join-Path $env:TEMP 'qlskdd-demo-report.csv'
$from = (Get-Date).AddDays(-1).ToString('yyyy-MM-dd')
$to = (Get-Date).AddDays(30).ToString('yyyy-MM-dd')
try {
    Invoke-WebRequest -Uri "$script:ApiBaseUrl/reports/events/export?from=$from&to=$to" `
        -Headers @{ Authorization = "Bearer $adminToken" } `
        -OutFile $reportPath -ErrorAction Stop
    Write-Host "✓ Báo cáo CSV lưu tại: $([System.IO.Path]::GetFullPath($reportPath))" -ForegroundColor Green
}
catch {
    Write-Warning "Không tải được CSV: $($_.Exception.Message)"
}

$eventUrl = "$($FrontendUrl.TrimEnd('/'))/events/$($event.id)"
Write-DemoStep 'Mở giao diện sự kiện vừa tạo'
Write-Host "Đăng nhập giao diện bằng $ParticipantUsername / (mật khẩu đã truyền vào script), sau đó xem sự kiện: $eventUrl"
if (-not $SkipOpenBrowser) { Start-Process $eventUrl }

Write-Host "`n✓ Demo API hoàn tất. Sự kiện mới: $eventName (ID $($event.id))." -ForegroundColor Green
Write-Host 'Ghi chú: mỗi lần chạy sẽ tạo thêm một sự kiện demo mới.' -ForegroundColor DarkGray
