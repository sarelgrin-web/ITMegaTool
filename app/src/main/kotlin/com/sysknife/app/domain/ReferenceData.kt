package com.sysknife.app.domain

data class ReferenceItem(
  val code: String,
  val title: String,
  val detail: String,
  val category: String,
)

object ReferenceData {
  val commonPorts =
    listOf(
      ReferenceItem("20/21", "FTP", "File Transfer Protocol (Data / Control)", "Ports"),
      ReferenceItem("22", "SSH / SFTP", "Secure Shell remote admin & file transfer", "Ports"),
      ReferenceItem("23", "Telnet", "Unencrypted legacy console (avoid in prod)", "Ports"),
      ReferenceItem("25", "SMTP", "Mail relay between mail servers", "Ports"),
      ReferenceItem("53", "DNS", "Domain Name System (UDP queries, TCP zone xfer)", "Ports"),
      ReferenceItem("67/68", "DHCP", "Dynamic Host Configuration Protocol (UDP)", "Ports"),
      ReferenceItem("80", "HTTP", "Unencrypted web traffic", "Ports"),
      ReferenceItem("123", "NTP", "Network Time Protocol (UDP)", "Ports"),
      ReferenceItem("161/162", "SNMP", "Network monitoring & traps (UDP)", "Ports"),
      ReferenceItem("389/636", "LDAP / LDAPS", "Active Directory / directory services", "Ports"),
      ReferenceItem("443", "HTTPS", "TLS-encrypted web / REST / gRPC", "Ports"),
      ReferenceItem("445", "SMB", "Windows file shares & Active Directory", "Ports"),
      ReferenceItem("514", "Syslog", "Centralized log shipping (UDP)", "Ports"),
      ReferenceItem("587", "SMTP Submission", "Authenticated STARTTLS mail submission", "Ports"),
      ReferenceItem("1433", "MSSQL", "Microsoft SQL Server", "Ports"),
      ReferenceItem("3306", "MySQL / MariaDB", "Relational database", "Ports"),
      ReferenceItem("3389", "RDP", "Windows Remote Desktop Protocol", "Ports"),
      ReferenceItem("5432", "PostgreSQL", "Relational database", "Ports"),
      ReferenceItem("6379", "Redis", "In-memory cache / message broker", "Ports"),
      ReferenceItem("6443", "Kubernetes API", "k8s control plane kube-apiserver", "Ports"),
    )

  val httpStatusCodes =
    listOf(
      ReferenceItem("200", "OK", "Request succeeded", "HTTP"),
      ReferenceItem("201", "Created", "New resource created", "HTTP"),
      ReferenceItem("204", "No Content", "Succeeded with empty response body", "HTTP"),
      ReferenceItem("301", "Moved Permanently", "Permanent redirect (cached by browsers)", "HTTP"),
      ReferenceItem("302", "Found", "Temporary redirect", "HTTP"),
      ReferenceItem("304", "Not Modified", "Cached ETag / Last-Modified still valid", "HTTP"),
      ReferenceItem("400", "Bad Request", "Malformed syntax or validation failure", "HTTP"),
      ReferenceItem("401", "Unauthorized", "Authentication required or token invalid", "HTTP"),
      ReferenceItem("403", "Forbidden", "Authenticated but lacks permission", "HTTP"),
      ReferenceItem("404", "Not Found", "Resource does not exist at URI", "HTTP"),
      ReferenceItem("408", "Request Timeout", "Client took too long to send request", "HTTP"),
      ReferenceItem("429", "Too Many Requests", "Rate limit exceeded — honor Retry-After", "HTTP"),
      ReferenceItem("500", "Internal Server Error", "Unhandled backend exception", "HTTP"),
      ReferenceItem("502", "Bad Gateway", "Upstream proxy/app returned invalid response", "HTTP"),
      ReferenceItem("503", "Service Unavailable", "Overloaded or in maintenance mode", "HTTP"),
      ReferenceItem("504", "Gateway Timeout", "Upstream server failed to reply in time", "HTTP"),
    )

  val ethernetPinouts =
    listOf(
      ReferenceItem("Pin 1", "T568B: White/Orange", "T568A: White/Green (TX+ / RX+)", "Wiring"),
      ReferenceItem("Pin 2", "T568B: Orange", "T568A: Green (TX- / RX-)", "Wiring"),
      ReferenceItem("Pin 3", "T568B: White/Green", "T568A: White/Orange (RX+ / TX+)", "Wiring"),
      ReferenceItem("Pin 4", "T568B: Blue", "T568A: Blue (Bi-dir / PoE)", "Wiring"),
      ReferenceItem("Pin 5", "T568B: White/Blue", "T568A: White/Blue (Bi-dir / PoE)", "Wiring"),
      ReferenceItem("Pin 6", "T568B: Green", "T568A: Orange (RX- / TX-)", "Wiring"),
      ReferenceItem("Pin 7", "T568B: White/Brown", "T568A: White/Brown (Bi-dir / PoE)", "Wiring"),
      ReferenceItem("Pin 8", "T568B: Brown", "T568A: Brown (Bi-dir / PoE)", "Wiring"),
    )

  val cidrTable =
    listOf(
      ReferenceItem("/32", "255.255.255.255", "1 host — single host route / loopback", "CIDR"),
      ReferenceItem("/31", "255.255.255.254", "2 usable — RFC 3021 point-to-point link", "CIDR"),
      ReferenceItem("/30", "255.255.255.252", "2 usable (4 total) — WAN transit link", "CIDR"),
      ReferenceItem("/29", "255.255.255.248", "6 usable (8 total) — small DMZ / static block", "CIDR"),
      ReferenceItem("/28", "255.255.255.240", "14 usable (16 total) — small branch subnet", "CIDR"),
      ReferenceItem("/27", "255.255.255.224", "30 usable (32 total) — server VLAN", "CIDR"),
      ReferenceItem("/26", "255.255.255.192", "62 usable (64 total) — office floor VLAN", "CIDR"),
      ReferenceItem("/25", "255.255.255.128", "126 usable (128 total) — half Class C", "CIDR"),
      ReferenceItem("/24", "255.255.255.0", "254 usable (256 total) — standard LAN", "CIDR"),
      ReferenceItem("/22", "255.255.252.0", "1,022 usable (1,024 total) — campus Wi-Fi", "CIDR"),
      ReferenceItem("/16", "255.255.0.0", "65,534 usable — VPC / enterprise site", "CIDR"),
      ReferenceItem("/8", "255.0.0.0", "16,777,214 usable — RFC 1918 10.0.0.0/8", "CIDR"),
    )

  val allItems: List<ReferenceItem> = commonPorts + httpStatusCodes + ethernetPinouts + cidrTable
}
