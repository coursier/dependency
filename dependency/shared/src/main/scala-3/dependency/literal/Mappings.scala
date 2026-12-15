package dependency.literal

import java.util.UUID

import scala.quoted.{Expr => QExpr, _}

private[literal] final case class Mappings(mappings: List[(String, QExpr[String])]) {

  def input(inputs: Seq[String]): String =
    (inputs.zip(mappings).flatMap { case (s, (id, _)) => Seq(s, id) } ++
      inputs.drop(mappings.length)).mkString

  // Substitutes the placeholders of interpolated values in msg back with their code
  def userMessage(msg: String)(using Quotes): String =
    mappings.foldLeft(msg) {
      case (acc, (id, expr)) =>
        acc.replace(id, "${" + expr.show + "}")
    }

  private def indices(str: String, subString: String): List[Int] = {
    def helper(from: Int): List[Int] = {
      val idx = str.indexOf(subString, from)
      if (idx < 0) Nil
      else idx :: helper(idx + subString.length)
    }
    helper(0)
  }

  // substitutions must be sorted by index. Each interpolated value is checked not to be null
  // (rather than being converted to "null"), and empty literal parts are left out.
  private def insertExpr(str: String, substitutions: List[(Int, Int, QExpr[String])])(using
    Quotes
  ): QExpr[String] = {
    def literal(s: String): List[QExpr[String]] =
      if (s.isEmpty) Nil else List(QExpr(s))
    val (parts, end) = substitutions.foldLeft((List.empty[QExpr[String]], 0)) {
      case ((acc, from), (idx, idLen, insert)) =>
        val checked = '{ LiteralChecks.nonNull($insert, ${ QExpr(insert.show) }) }
        (acc ::: literal(str.substring(from, idx)) ::: List(checked), idx + idLen)
    }
    parts ::: literal(str.substring(end)) match {
      case Nil    => QExpr(str)
      case h :: t => t.foldLeft(h)((acc, part) => '{ $acc + $part })
    }
  }

  def Expr(str: String)(using Quotes): QExpr[String] = {

    val substitutions = mappings
      .flatMap {
        case (id, expr) =>
          val indices0 = indices(str, id)
          indices0.map(idx => (idx, id.length, expr))
      }
      .sortBy(_._1)

    insertExpr(str, substitutions)
  }

  def stringOption(opt: Option[String])(using Quotes): QExpr[Option[String]] =
    opt match {
      case None        => '{ None }
      case Some(value) => '{ Some(${ Expr(value) }) }
    }
  def mapStringString(map: Map[String, String])(using Quotes): QExpr[Map[String, String]] = {
    val entries = map.toVector.sorted.map {
      case (k, v) => '{ (${ Expr(k) }, ${ Expr(v) }) }
    }
    '{ Map(${ Varargs(entries) }: _*) }
  }

  def seqStringStringOption(seq: Seq[(String, Option[String])])(using
    Quotes
  ): QExpr[Seq[(String, Option[String])]] = {
    val entries = seq.map {
      case (k, v) => '{ (${ Expr(k) }, ${ stringOption(v) }) }
    }
    '{ Seq(${ Varargs(entries) }: _*) }
  }

}

object Mappings {
  def from(inputs: Seq[String], argsExpr: QExpr[Seq[String]])(using Quotes): Mappings = {
    // Splicing each argument expression individually, so that each of them is
    // evaluated only once (splicing argsExpr itself would evaluate all of them
    // anew for each argument)
    val args = argsExpr match {
      case Varargs(args0) => args0
      case _              =>
        quotes.reflect.report.errorAndAbort(
          "Interpolated values must be passed individually",
          argsExpr
        )
    }
    // inputs are the parts of the StringContext, there must be one more of them than args
    if (inputs.length != args.length + 1)
      quotes.reflect.report.errorAndAbort(
        s"Expected ${inputs.length - 1} interpolated value(s), got ${args.length}"
      )
    val mappings = args.toList.map { arg =>
      val id = UUID.randomUUID().toString.filter(_ != '-')
      (id, arg)
    }
    Mappings(mappings)
  }
}
