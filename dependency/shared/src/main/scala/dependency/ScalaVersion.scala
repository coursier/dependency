package dependency

object ScalaVersion {

  // adapted from https://github.com/com-lihaoyi/mill/blob/5a62e25c031bc809386f6f9a9962154d990139b4/scalalib/api/src/ZincWorkerApi.scala#L83-L132

  // MinorPreReleaseVersion: pre-releases of x.y.z with z > 0 and a single tag (-M1, -RC1,
  // -SNAPSHOT, …) are compatible with x.y, like sbt's CrossVersionUtil.scalaApiVersion says
  private val ReleaseVersion         = raw"""(\d+)\.(\d+)\.(\d+)""".r
  private val MinorPreReleaseVersion = raw"""(\d+)\.(\d+)\.([1-9]\d*)-\w+(?:\.\w+)*""".r
  private val DottyVersion           = raw"""0\.(\d+)\.(\d+).*""".r
  private val Scala3EarlyVersion     = raw"""3\.0\.0-(\w+).*""".r
  private val Scala3Version          = raw"""3\.(\d+)\.(\d+).*""".r
  private val NightlyVersion         = raw"""(\d+)\.(\d+)\.(\d+)-bin-[a-f0-9]*""".r
  private val TypelevelVersion       = raw"""(\d+)\.(\d+)\.(\d+)-bin-typelevel.*""".r

  // Scala.js and Scala Native versions
  private val PlatformVersion = """^([0-9]+)\.([0-9]+)\.([0-9]+)(-.*)?$""".r

  def binary(scalaVersion: String): String =
    scalaVersion match {
      case Scala3EarlyVersion(milestone)           => s"3.0.0-$milestone"
      case Scala3Version(_, _)                     => "3"
      case ReleaseVersion(major, minor, _)         => s"$major.$minor"
      case MinorPreReleaseVersion(major, minor, _) => s"$major.$minor"
      case NightlyVersion(major, minor, _)         => s"$major.$minor"
      case DottyVersion(minor, _)                  => s"0.$minor"
      case TypelevelVersion(major, minor, _)       => s"$major.$minor"
      case _                                       => scalaVersion
    }

  def jsBinary(scalaJsVersion: String): Option[String] =
    scalaJsVersion match {
      // before 1.0, binary versions were like "0.6"
      case PlatformVersion("0", minor, _, _) =>
        Some(s"0.$minor")
      case PlatformVersion(major, "0", "0", suffix) if suffix != null =>
        Some(s"$major.0$suffix")
      case PlatformVersion(major, _, _, _) =>
        Some(major)
      case _ =>
        None
    }

  def nativeBinary(scalaNativeVersion: String): Option[String] =
    scalaNativeVersion match {
      case PlatformVersion(_, _, "0", suffix) if suffix != null =>
        Some(scalaNativeVersion)
      case PlatformVersion(major, minor, _, _) =>
        Some(s"$major.$minor")
      case _ =>
        None
    }
}
