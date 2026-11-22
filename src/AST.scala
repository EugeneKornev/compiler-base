object Json:
  def esc(s: String): String =
    val sb = StringBuilder()
    s.foreach {
      case '\\' => sb.append("\\\\")
      case '"'  => sb.append("\\\"")
      case '\n' => sb.append("\\n")
      case '\r' => sb.append("\\r")
      case '\t' => sb.append("\\t")
      case c if c < ' ' => sb.append("\\u").append("%04x".format(c.toInt))
      case c => sb.append(c)
    }
    sb.toString

  def optField(key: String, value: Option[String]): String =
    value match
      case Some(v) => s""", "$key": "${esc(v)}""""
      case None    => ""

trait ASTNode:
  def line: Int
  def column: Int
  def kind: String
  def elems: List[ASTNode]

  def extraFieldsStr: String = ""

  def toJson: String =
    val elemsStr = elems.map(_.toJson).mkString(", ")
    s"""{"line": $line, "column": $column, "kind": "$kind"$extraFieldsStr, "elems": [$elemsStr]}"""

case class Program(elems: List[ASTNode], line: Int, column: Int) extends ASTNode:
  def kind = "Program"

// elems = [ident] or [ident, init]. Struct fields are Declare nodes with mut = "val".
case class Declare(mut: String, ident: Ident, init: Option[ASTNode], line: Int, column: Int, declType: Option[String] = None) extends ASTNode:
  def kind = "Declare"
  def elems: List[ASTNode] = ident :: init.toList
  override def extraFieldsStr = s""", "mut": "$mut"""" + Json.optField("type", declType)

// elems = [target, value]; target is Ident, FieldAccess or Subscript.
case class Assign(target: ASTNode, expr: ASTNode, line: Int, column: Int) extends ASTNode:
  def kind = "Assign"
  def elems = List(target, expr)

case class StructDecl(name: Ident, fields: List[Declare], line: Int, column: Int) extends ASTNode:
  def kind = "StructDecl"
  def elems: List[ASTNode] = name :: fields

case class FieldAccess(base: ASTNode, name: Ident, line: Int, column: Int) extends ASTNode:
  def kind = "FieldAccess"
  def elems = List(base, name)

case class Subscript(base: ASTNode, index: ASTNode, line: Int, column: Int) extends ASTNode:
  def kind = "Subscript"
  def elems = List(base, index)

case class Return(expr: Option[ASTNode], line: Int, column: Int) extends ASTNode:
  def kind = "Return"
  def elems = expr.toList

case class BinOp(op: String, left: ASTNode, right: ASTNode, line: Int, column: Int) extends ASTNode:
  def kind = "BinOp"
  def elems = List(left, right)
  override def extraFieldsStr = s""", "value": "$op""""

case class UnaryOp(op: String, expr: ASTNode, line: Int, column: Int) extends ASTNode:
  def kind = "Unary"
  def elems = List(expr)
  override def extraFieldsStr = s""", "value": "$op""""

case class Ident(name: String, line: Int, column: Int) extends ASTNode:
  def kind = "Ident"
  def elems = List()
  override def extraFieldsStr = s""", "value": "${Json.esc(name)}""""

case class IntLiteral(value: String, line: Int, column: Int) extends ASTNode:
  def kind = "IntLiteral"
  def elems = List()
  override def extraFieldsStr = s""", "value": $value"""

case class BoolLiteral(value: Boolean, line: Int, column: Int) extends ASTNode:
  def kind = "BoolLiteral"
  def elems = List()
  override def extraFieldsStr = s""", "value": $value"""

case class StringLiteral(value: String, line: Int, column: Int) extends ASTNode:
  def kind = "StringLiteral"
  def elems = List()
  override def extraFieldsStr = s""", "value": "${Json.esc(value)}""""

case class Cast(expr: ASTNode, targetType: String, line: Int, column: Int) extends ASTNode:
  def kind = "Cast"
  def elems = List(expr)
  override def extraFieldsStr = s""", "type": "${Json.esc(targetType)}""""

case class If(cond: ASTNode, thenBody: ASTNode, elseBody: Option[ASTNode], line: Int, column: Int) extends ASTNode:
  def kind = "If"
  def elems = List(cond, thenBody) ++ elseBody.toList

case class While(cond: ASTNode, body: ASTNode, line: Int, column: Int) extends ASTNode:
  def kind = "While"
  def elems = List(cond, body)

case class Break(line: Int, column: Int) extends ASTNode:
  def kind = "Break"
  def elems = List()

case class Continue(line: Int, column: Int) extends ASTNode:
  def kind = "Continue"
  def elems = List()

case class Block(statements: List[ASTNode], line: Int, column: Int) extends ASTNode:
  def kind = "Block"
  def elems = statements

case class ErrorNode(line: Int, column: Int) extends ASTNode:
  def kind = "Error"
  def elems = List()

case class Param(ident: Ident, paramType: String, line: Int, column: Int) extends ASTNode:
  def kind = "Param"
  def elems = List(ident)
  def name: String = ident.name
  override def extraFieldsStr = s""", "type": "${Json.esc(paramType)}""""

case class ExternDecl(name: Ident, params: List[Param], returnType: Option[String], line: Int, column: Int) extends ASTNode:
  def kind = "ExternDecl"
  def elems = name :: params
  override def extraFieldsStr = Json.optField("returnType", returnType)

case class FuncDecl(name: Ident, params: List[Param], body: ASTNode, returnType: Option[String], line: Int, column: Int) extends ASTNode:
  def kind = "FuncDecl"
  def elems = (name :: params) :+ body
  override def extraFieldsStr = Json.optField("returnType", returnType)

case class Call(callee: ASTNode, args: List[ASTNode], line: Int, column: Int) extends ASTNode:
  def kind = "Call"
  def elems = callee :: args