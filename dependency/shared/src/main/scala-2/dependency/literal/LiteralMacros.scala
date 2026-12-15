package dependency.literal

import java.util.UUID

import scala.language.experimental.macros
import scala.reflect.macros.whitebox

abstract class LiteralMacros(val c: whitebox.Context) {
  import c.universe._

  protected def unsafeGetPrefixString(): String =
    c.prefix.tree match {
      case Apply(_, List(Apply(_, Literal(Constant(string: String)) :: Nil))) => string
      case Apply(_, List(Apply(_, values)))                                   =>
        c.abort(c.enclosingPosition, s"Only a single String literal is allowed here (got $values)")
      case l => c.abort(c.enclosingPosition, "Only a single String literal is allowed here")
    }

  private def values(trees: List[Tree]): List[String] =
    trees match {
      case Nil                                       => Nil
      case Literal(Constant(string: String)) :: tail =>
        string :: values(tail)
      case _ =>
        c.abort(c.enclosingPosition, "Only a String literal is allowed here")
    }

  protected def unsafeGetPrefixStrings(): List[String] =
    c.prefix.tree match {
      case Apply(_, List(Apply(_, trees))) => values(trees)
      case l => c.abort(c.enclosingPosition, "Only a String literal is allowed here")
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
  private def insertExpr(str: String, substitutions: List[(Int, Int, c.Tree)]): c.Tree = {
    def literal(s: String): List[c.Tree] =
      if (s.isEmpty) Nil else List(q"$s")
    val (parts, end) = substitutions.foldLeft((List.empty[c.Tree], 0)) {
      case ((acc, from), (idx, idLen, insert)) =>
        val checked =
          q"_root_.dependency.literal.LiteralChecks.nonNull($insert, ${showCode(insert)})"
        (acc ::: literal(str.substring(from, idx)) ::: List(checked), idx + idLen)
    }
    parts ::: literal(str.substring(end)) match {
      case Nil    => q"$str"
      case h :: t => t.foldLeft(h)((acc, part) => q"$acc + $part")
    }
  }

  protected final type Mappings = Seq[(String, c.Tree)]

  protected def applyMappings(str: String, mappings: Mappings): c.Expr[String] = {
    val substitutions = mappings
      .iterator
      .zipWithIndex
      .flatMap {
        case ((id, expr), i) =>
          val indices0 = indices(str, id)
          indices0.map(idx => (idx, id.length, expr))
      }
      .toList
      .sortBy(_._1)
    val tree = insertExpr(str, substitutions)
    c.Expr(tree)
  }

  // inputs are the parts of the StringContext, there must be one more of them than args
  protected def checkArgCount(inputs: Seq[String], args: Seq[c.Tree]): Unit =
    if (inputs.length != args.length + 1)
      c.abort(
        c.enclosingPosition,
        s"Expected ${inputs.length - 1} interpolated value(s), got ${args.length}"
      )

  def mappings(args: Seq[c.Tree]): Mappings =
    args.map(arg => (UUID.randomUUID().toString.filter(_ != '-'), arg))
  // Substitutes the placeholders of interpolated values in msg back with their code
  protected def userMessage(msg: String, mappings: Mappings): String =
    mappings.foldLeft(msg) {
      case (acc, (id, tree)) =>
        acc.replace(id, "${" + showCode(tree) + "}")
    }

  def input(inputs: Seq[String], mappings: Mappings): String =
    (inputs.zip(mappings).flatMap { case (s, (id, _)) => Seq(s, id) } ++
      inputs.drop(mappings.length)).mkString
}
