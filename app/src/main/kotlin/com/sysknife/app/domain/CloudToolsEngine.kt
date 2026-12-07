package com.sysknife.app.domain

import java.net.InetSocketAddress
import java.net.Socket
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

enum class CloudProvider(
  val shortName: String,
  val displayName: String,
  val cliName: String,
  val reservedIpsPerSubnet: Int,
  val reservedIpNotes: String,
  val defaultRegion: String,
  val defaultProjectOrSub: String,
  val defaultResource: String,
) {
  AWS(
    shortName = "AWS",
    displayName = "Amazon Web Services",
    cliName = "aws",
    reservedIpsPerSubnet = 5,
    reservedIpNotes = "Reserves 5 IPs: network (.0), VPC router (.1), DNS (.2), future (.3), broadcast",
    defaultRegion = "eu-central-1",
    defaultProjectOrSub = "prod-account",
    defaultResource = "prod-eks-cluster",
  ),
  AZURE(
    shortName = "Azure",
    displayName = "Microsoft Azure",
    cliName = "az",
    reservedIpsPerSubnet = 5,
    reservedIpNotes = "Reserves 5 IPs: network (.0), gateway (.1), Azure DNS (.2, .3), broadcast",
    defaultRegion = "westeurope",
    defaultProjectOrSub = "prod-rg",
    defaultResource = "prod-aks-cluster",
  ),
  GCP(
    shortName = "Google Cloud",
    displayName = "Google Cloud (GCP)",
    cliName = "gcloud",
    reservedIpsPerSubnet = 4,
    reservedIpNotes = "Reserves 4 IPs: network (.0), default gateway (.1), second-to-last, broadcast",
    defaultRegion = "europe-west1",
    defaultProjectOrSub = "my-gcp-project",
    defaultResource = "prod-gke-cluster",
  ),
  ;

  companion object {
    fun fromName(name: String?): CloudProvider =
      entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: GCP
  }
}

data class CloudRegionEndpoint(
  val code: String,
  val location: String,
  val host: String,
)

data class CloudLatencyResult(
  val region: CloudRegionEndpoint,
  val latencyMs: Long?,
  val error: String? = null,
)

data class CloudCliSnippet(
  val label: String,
  val command: String,
)

data class CloudSubnetResult(
  val cidr: String,
  val totalIps: Long,
  val reservedIps: Int,
  val usableCloudIps: Long,
  val notes: String,
)

object CloudToolsEngine {
  fun regionsFor(provider: CloudProvider): List<CloudRegionEndpoint> =
    when (provider) {
      CloudProvider.AWS ->
        listOf(
          CloudRegionEndpoint("us-east-1", "N. Virginia", "dynamodb.us-east-1.amazonaws.com"),
          CloudRegionEndpoint("us-west-2", "Oregon", "dynamodb.us-west-2.amazonaws.com"),
          CloudRegionEndpoint("eu-west-1", "Ireland", "dynamodb.eu-west-1.amazonaws.com"),
          CloudRegionEndpoint("eu-central-1", "Frankfurt", "dynamodb.eu-central-1.amazonaws.com"),
          CloudRegionEndpoint("il-central-1", "Tel Aviv", "dynamodb.il-central-1.amazonaws.com"),
          CloudRegionEndpoint("ap-northeast-1", "Tokyo", "dynamodb.ap-northeast-1.amazonaws.com"),
        )
      CloudProvider.AZURE ->
        listOf(
          CloudRegionEndpoint("eastus", "East US", "eastus.management.azure.com"),
          CloudRegionEndpoint("westeurope", "West Europe", "westeurope.management.azure.com"),
          CloudRegionEndpoint("northeurope", "North Europe", "northeurope.management.azure.com"),
          CloudRegionEndpoint("uksouth", "UK South", "uksouth.management.azure.com"),
          CloudRegionEndpoint("israelcentral", "Israel Central", "israelcentral.management.azure.com"),
          CloudRegionEndpoint("eastasia", "East Asia", "eastasia.management.azure.com"),
        )
      CloudProvider.GCP ->
        listOf(
          CloudRegionEndpoint("us-central1", "Iowa", "us-central1-run.googleapis.com"),
          CloudRegionEndpoint("us-east1", "South Carolina", "us-east1-run.googleapis.com"),
          CloudRegionEndpoint("europe-west1", "Belgium", "europe-west1-run.googleapis.com"),
          CloudRegionEndpoint("europe-west4", "Netherlands", "europe-west4-run.googleapis.com"),
          CloudRegionEndpoint("me-west1", "Tel Aviv", "me-west1-run.googleapis.com"),
          CloudRegionEndpoint("asia-east1", "Taiwan", "asia-east1-run.googleapis.com"),
        )
    }

  suspend fun benchmarkRegions(provider: CloudProvider, timeoutMs: Int = 2500): List<CloudLatencyResult> =
    withContext(Dispatchers.IO) {
      coroutineScope {
        regionsFor(provider)
          .map { region ->
            async {
              val start = System.currentTimeMillis()
              try {
                Socket().use { socket ->
                  socket.connect(InetSocketAddress(region.host, 443), timeoutMs)
                  CloudLatencyResult(region, (System.currentTimeMillis() - start).coerceAtLeast(1L))
                }
              } catch (e: Exception) {
                CloudLatencyResult(region, null, e.message ?: "Timeout")
              }
            }
          }
          .awaitAll()
          .sortedBy { it.latencyMs ?: Long.MAX_VALUE }
      }
    }

  fun calculateCloudSubnet(provider: CloudProvider, cidr: String): CloudSubnetResult? {
    val parts = cidr.trim().split('/')
    if (parts.size != 2) return null
    val prefix = parts[1].toIntOrNull() ?: return null
    val info = SubnetCalculator.calculate(parts[0], prefix) ?: return null
    val usable = (info.totalAddresses - provider.reservedIpsPerSubnet).coerceAtLeast(0L)
    return CloudSubnetResult(
      cidr = info.cidrNotation,
      totalIps = info.totalAddresses,
      reservedIps = provider.reservedIpsPerSubnet,
      usableCloudIps = usable,
      notes = provider.reservedIpNotes,
    )
  }

  fun buildCliSnippets(
    provider: CloudProvider,
    projectOrGroup: String,
    region: String,
    resource: String,
  ): List<CloudCliSnippet> {
    val proj = projectOrGroup.trim().ifBlank { provider.defaultProjectOrSub }
    val reg = region.trim().ifBlank { provider.defaultRegion }
    val res = resource.trim().ifBlank { provider.defaultResource }

    return when (provider) {
      CloudProvider.AWS ->
        listOf(
          CloudCliSnippet("CHECK CALLER IDENTITY", "aws sts get-caller-identity --output table"),
          CloudCliSnippet("LIST RUNNING EC2 INSTANCES", "aws ec2 describe-instances --region $reg --filters Name=instance-state-name,Values=running --query 'Reservations[].Instances[].[InstanceId,PrivateIpAddress,PublicIpAddress,Tags[?Key==`Name`].Value|[0]]' --output table"),
          CloudCliSnippet("SSM SECURE SESSION (NO SSH PORT)", "aws ssm start-session --region $reg --target $res"),
          CloudCliSnippet("UPDATE EKS KUBECONFIG", "aws eks update-kubeconfig --region $reg --name $res"),
          CloudCliSnippet("SYNC S3 BUCKET", "aws s3 sync ./local-dir s3://$res/ --region $reg"),
          CloudCliSnippet("IMDSv2 INSTANCE METADATA", "TOKEN=$(curl -sX PUT http://169.254.169.254/latest/api/token -H 'X-aws-ec2-metadata-token-ttl-seconds: 21600') && curl -sH \"X-aws-ec2-metadata-token: \$TOKEN\" http://169.254.169.254/latest/meta-data/"),
        )
      CloudProvider.AZURE ->
        listOf(
          CloudCliSnippet("SHOW ACTIVE SUBSCRIPTION", "az account show --output table"),
          CloudCliSnippet("LIST VMS WITH IPS", "az vm list-ip-addresses --resource-group $proj --output table"),
          CloudCliSnippet("AZURE BASTION / SSH CONNECT", "az ssh vm --resource-group $proj --name $res"),
          CloudCliSnippet("GET AKS KUBECONFIG", "az aks get-credentials --resource-group $proj --name $res --overwrite-existing"),
          CloudCliSnippet("CHECK NSG EFFECTIVE RULES", "az network nic list-effective-nsg --resource-group $proj --name $res --output table"),
          CloudCliSnippet("AZURE IMDS METADATA", "curl -sH 'Metadata: true' 'http://169.254.169.254/metadata/instance?api-version=2021-02-01'"),
        )
      CloudProvider.GCP ->
        listOf(
          CloudCliSnippet("SHOW ACTIVE AUTH & PROJECT", "gcloud auth list && gcloud config list"),
          CloudCliSnippet("LIST COMPUTE INSTANCES", "gcloud compute instances list --project=$proj --filter=\"zone:($reg*)\""),
          CloudCliSnippet("IAP SECURE SSH TUNNEL", "gcloud compute ssh $res --project=$proj --tunnel-through-iap"),
          CloudCliSnippet("GET GKE KUBECONFIG", "gcloud container clusters get-credentials $res --region=$reg --project=$proj"),
          CloudCliSnippet("CLOUD STORAGE RSYNC", "gcloud storage rsync -r ./local-dir gs://$res --project=$proj"),
          CloudCliSnippet("GCP METADATA SERVER", "curl -sH 'Metadata-Flavor: Google' http://metadata.google.internal/computeMetadata/v1/instance/?recursive=true"),
        )
    }
  }

  fun benchmarkToMarkdown(provider: CloudProvider, results: List<CloudLatencyResult>): String =
    buildString {
      appendLine("### ${provider.displayName} Regional Latency Benchmark")
      results.forEach { r ->
        val ms = r.latencyMs?.let { "$it ms" } ?: "Timeout (${r.error})"
        appendLine("- **${r.region.code}** (${r.region.location}): `$ms`")
      }
    }
}
