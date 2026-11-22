class CodeGen:
  var hasErrors = false

  private case class VarInfo(mut: String, ptr: String, tpe: String)
  private case class Typed(value: String, tpe: String)
  private case class Sig(paramTypes: List[String], returnType: String, isExtern: Boolean)
  private case class StructInfo(fields: List[(String, String)]):
    def indexOf(name: String): Option[Int] =
      val i = fields.indexWhere(_._1 == name)
      if i >= 0 then Some(i) else None
    def typeOf(name: String): Option[String] =
      fields.find(_._1 == name).map(_._2)

  private val sb = new StringBuilder
  private val allocas = new StringBuilder
  private val globals = new StringBuilder
  private val extraDecls = new StringBuilder

  private var tmpCounter = 0
  private var labelCounter = 0
  private var stringCounter = 0
  private var stringPool: Map[String, String] = Map()
  private var strcmpDeclared = false
  private var memcpyDeclared = false

  private var scopes: List[Map[String, VarInfo]] = List(Map())
  private var loops: List[(String, String)] = Nil
  private var terminated = false
  private var curBlock = "entry"
  private var currentRet: String = "Int64"
  private var sigs: Map[String, Sig] = Map()
  private var structs: Map[String, StructInfo] = Map()
  private var structOrder: List[String] = Nil
  private val sizeCache = scala.collection.mutable.Map[String, BigInt]()

  private val MaxDepth = 64
  private val MaxBytes: BigInt = BigInt(1) << 30

  private val IntTypes = Set("Int8", "Int16", "Int32", "Int64")
  private val CmpOps = Set("==", "!=", "<", ">", "<=", ">=")

  private def isInt(t: String): Boolean = IntTypes.contains(t)
  private def isCmp(op: String): Boolean = CmpOps.contains(op)

  // "Array[N](Elem)" -> (N, Elem). The leftmost bracket is the outermost array.
  private def arrayParts(t: String): Option[(Long, String)] =
    if !t.startsWith("Array[") then None
    else
      val close = t.indexOf(']')
      if close < 0 || close + 1 >= t.length || t.charAt(close + 1) != '(' || !t.endsWith(")") then None
      else
        try Some((t.substring(6, close).toLong, t.substring(close + 2, t.length - 1)))
        catch case _: NumberFormatException => None

  private def isArray(t: String): Boolean = arrayParts(t).isDefined
  private def isStruct(t: String): Boolean = structs.contains(t)
  private def isAggregate(t: String): Boolean = isArray(t) || isStruct(t)

  private def bits(t: String): Int = t match
    case "Int8"  => 8
    case "Int16" => 16
    case "Int32" => 32
    case "Int64" => 64
    case "Bool"  => 1
    case _       => 64

  private def llvm(t: String): String = t match
    case "Int8"   => "i8"
    case "Int16"  => "i16"
    case "Int32"  => "i32"
    case "Int64"  => "i64"
    case "Bool"   => "i1"
    case "String" => "ptr"
    case "Void"   => "void"
    case _ =>
      arrayParts(t) match
        case Some((n, e)) => s"[$n x ${llvm(e)}]"
        case None         => if isStruct(t) then s"%$t" else "i64"

  private def align(t: String): Int = alignOf(t, 0)

  private def alignOf(t: String, depth: Int): Int =
    if depth > MaxDepth then 8
    else
      t match
        case "Int8" | "Bool" => 1
        case "Int16"         => 2
        case "Int32"         => 4
        case _ =>
          arrayParts(t) match
            case Some((_, e)) => alignOf(e, depth + 1)
            case None =>
              structs.get(t) match
                case Some(info) => info.fields.map(f => alignOf(f._2, depth + 1)).maxOption.getOrElse(1)
                case None       => 8

  private def zeroOf(t: String): String = t match
    case "Bool"   => "false"
    case "String" => "null"
    case _ if isAggregate(t) => "zeroinitializer"
    case _        => "0"

  // Size as a constant expression, so padding never has to be computed by hand.
  private def sizeOf(t: String): String =
    s"ptrtoint (ptr getelementptr (${llvm(t)}, ptr null, i32 1) to i64)"

  // Conservative size estimate (no padding), capped at MaxBytes + 1, used only to reject huge types.
  private def approxBytes(t: String, depth: Int = 0): BigInt =
    if depth > MaxDepth then MaxBytes + 1
    else
      sizeCache.get(t) match
        case Some(v) => v
        case None =>
          val v = computeBytes(t, depth)
          sizeCache(t) = v
          v

  private def computeBytes(t: String, depth: Int): BigInt =
    val raw: BigInt =
      arrayParts(t) match
        case Some((n, e)) => BigInt(n) * approxBytes(e, depth + 1)
        case None =>
          structs.get(t) match
            case Some(info) =>
              info.fields.foldLeft(BigInt(0))((acc, f) => acc + approxBytes(f._2, depth + 1))
            case None =>
              t match
                case "Int8" | "Bool" => BigInt(1)
                case "Int16"         => BigInt(2)
                case "Int32"         => BigInt(4)
                case _               => BigInt(8)
    raw.min(MaxBytes + 1)

  private def intConst(text: String, tpe: String): String =
    val w = bits(tpe)
    val parsed =
      try BigInt(text)
      catch case _: NumberFormatException => BigInt(0)
    val modulus = BigInt(1) << w
    var v = parsed.mod(modulus)
    val half = BigInt(1) << (w - 1)
    if v >= half then v -= modulus
    v.toString

  private def error(n: ASTNode, msg: String): Unit =
    hasErrors = true
    System.err.println(s"Error: line ${n.line}, column ${n.column}: $msg")

  private def fresh(): String =
    tmpCounter += 1
    s"%t.$tmpCounter"

  private def newLabel(prefix: String): String =
    labelCounter += 1
    s"$prefix.$labelCounter"

  private def emit(s: String): Unit =
    sb.append("  ").append(s).append('\n')

  private def startBlock(label: String): Unit =
    sb.append(s"$label:\n")
    curBlock = label
    terminated = false

  private def branch(target: String): Unit =
    if !terminated then
      emit(s"br label %$target")
      terminated = true

  private def condBranch(c: String, t: String, f: String): Unit =
    emit(s"br i1 $c, label %$t, label %$f")
    terminated = true

  private def lookup(name: String): Option[VarInfo] =
    scopes.iterator.flatMap(_.get(name)).nextOption()

  private def withScope(body: => Unit): Unit =
    scopes = Map[String, VarInfo]() :: scopes
    body
    scopes = scopes.tail

  private def scoped(n: ASTNode): Unit = n match
    case _: Block => stmt(n)
    case _        => withScope(stmt(n))

  private def coerce(v: Typed, target: String, n: ASTNode): String =
    if v.tpe == target then v.value
    else
      error(n, s"type mismatch: expected $target, got ${v.tpe}")
      zeroOf(target)

  private def operandOf(v: Typed, t: String, n: ASTNode): String =
    if v.tpe == t then v.value
    else
      error(n, s"operator operands must both have type $t, got ${v.tpe}")
      zeroOf(t)

  private def asBool(v: Typed, n: ASTNode): String =
    if v.tpe == "Bool" then v.value
    else
      error(n, s"logical operators require Bool operands, got ${v.tpe}")
      "false"

  private def internString(s: String): String =
    stringPool.get(s) match
      case Some(name) => name
      case None =>
        val name = s"@.str.$stringCounter"
        stringCounter += 1
        stringPool = stringPool.updated(s, name)
        val bytes = s.getBytes(java.nio.charset.StandardCharsets.UTF_8)
        val esc = new StringBuilder
        bytes.foreach { b =>
          val c = b & 0xff
          if c >= 32 && c <= 126 && c != 34 && c != 92 then esc.append(c.toChar)
          else esc.append("\\").append("%02X".format(c))
        }
        esc.append("\\00")
        globals.append(s"$name = private constant [${bytes.length + 1} x i8] c\"$esc\"\n")
        name

  private def ensureStrcmp(): Unit =
    if !strcmpDeclared then
      strcmpDeclared = true
      if !sigs.contains("strcmp") then extraDecls.append("declare i32 @strcmp(ptr, ptr)\n")

  private def ensureMemcpy(): Unit =
    if !memcpyDeclared then
      memcpyDeclared = true
      extraDecls.append("declare void @llvm.memcpy.p0.p0.i64(ptr noalias nocapture writeonly, ptr noalias nocapture readonly, i64, i1 immarg)\n")

  private def emitCopy(dst: String, src: String, t: String): Unit =
    ensureMemcpy()
    emit(s"call void @llvm.memcpy.p0.p0.i64(ptr align 1 $dst, ptr align 1 $src, i64 ${sizeOf(t)}, i1 false)")

  // A struct type contains itself by value somewhere in its fields (infinite size).
  private def containsSelf(name: String): Boolean =
    var seen = Set[String]()
    def visit(t: String): Boolean =
      arrayParts(t) match
        case Some((_, e)) => visit(e)
        case None =>
          if t == name then true
          else if !isStruct(t) || seen.contains(t) then false
          else
            seen += t
            structs(t).fields.exists(f => visit(f._2))
    structs(name).fields.exists(f => visit(f._2))

  private def checkStruct(s: StructDecl): Unit =
    val name = s.name.name
    if containsSelf(name) then
      error(s, s"struct '$name' contains itself by value and would have infinite size")
    else if approxBytes(name) > MaxBytes then
      error(s, s"struct '$name' is too large")

  private def checkSized(t: String, n: ASTNode): Unit =
    if approxBytes(t) > MaxBytes then error(n, "type is too large (over 1 GiB)")

  private def checkParam(p: Param, isExtern: Boolean): Unit =
    val t = p.paramType
    if isArray(t) then error(p, "arrays cannot be passed to functions")
    else if isExtern && isStruct(t) then error(p, "structs cannot be passed to extern functions")
    checkSized(t, p)

  def generate(program: Program): String =
    sigs = Map()
    structs = Map()
    structOrder = Nil
    sizeCache.clear()

    program.elems.foreach {
      case s: StructDecl =>
        if !structs.contains(s.name.name) then structOrder = structOrder :+ s.name.name
        val fields = s.fields.map(f => (f.ident.name, f.declType.getOrElse("Int64")))
        structs = structs.updated(s.name.name, StructInfo(fields))
      case _ =>
    }

    program.elems.foreach {
      case e: ExternDecl =>
        sigs = sigs.updated(e.name.name, Sig(e.params.map(_.paramType), e.returnType.getOrElse("Int64"), true))
      case f: FuncDecl =>
        sigs = sigs.updated(f.name.name, Sig(f.params.map(_.paramType), f.returnType.getOrElse("Int64"), false))
      case _ =>
    }

    program.elems.foreach {
      case s: StructDecl => checkStruct(s)
      case _ =>
    }

    globals.clear()
    extraDecls.clear()
    stringCounter = 0
    stringPool = Map()
    strcmpDeclared = false
    memcpyDeclared = false

    val body = new StringBuilder
    program.elems.foreach {
      case e: ExternDecl => body.append(genExtern(e))
      case f: FuncDecl   => body.append(genFunc(f))
      case _: StructDecl => ()
      case other         => error(other, s"unexpected top-level node '${other.kind}'")
    }

    val out = new StringBuilder
    out.append("; ModuleID = 'spl'\n")
    out.append("source_filename = \"spl\"\n")
    out.append("target datalayout = \"e-m:e-p270:32:32-p271:32:32-p272:64:64-i64:64-i128:128-f80:128-n8:16:32:64-S128\"\n")
    out.append("target triple = \"x86_64-unknown-linux-gnu\"\n\n")
    val types = typeDefs()
    if types.nonEmpty then out.append(types).append('\n')
    if globals.length > 0 then out.append(globals.toString).append('\n')
    if extraDecls.length > 0 then out.append(extraDecls.toString).append('\n')
    out.append(body.toString)
    out.toString

  private def typeDefs(): String =
    structOrder.map { name =>
      val info = structs(name)
      val fs = info.fields.map(f => llvm(f._2)).mkString(", ")
      s"%$name = type { $fs }\n"
    }.mkString

  private def genExtern(e: ExternDecl): String =
    val ret = e.returnType.getOrElse("Int64")
    e.params.foreach(p => checkParam(p, true))
    if isAggregate(ret) then error(e, "extern functions cannot return structs or arrays")
    val ps = e.params.map(p => llvm(p.paramType)).mkString(", ")
    s"declare ${llvm(ret)} @${e.name.name}($ps)\n\n"

  private def genFunc(f: FuncDecl): String =
    sb.clear()
    allocas.clear()
    scopes = List(Map())
    loops = Nil
    terminated = false
    curBlock = "entry"
    currentRet = f.returnType.getOrElse("Int64")
    if isArray(currentRet) then error(f, "arrays cannot be returned from functions")

    f.params.zipWithIndex.foreach { (p, i) =>
      checkParam(p, false)
      if scopes.head.contains(p.name) then error(p, s"duplicate parameter '${p.name}'")
      else
        tmpCounter += 1
        val ptr = s"%v.${p.name}.$tmpCounter"
        val t = p.paramType
        scopes = scopes.head.updated(p.name, VarInfo("var", ptr, t)) :: scopes.tail
        allocas.append(s"  $ptr = alloca ${llvm(t)}, align ${align(t)}\n")
        emit(s"store ${llvm(t)} %$i, ptr $ptr, align ${align(t)}")
    }

    f.body match
      case Block(stmts, _, _) => stmts.foreach(stmt)
      case other              => stmt(other)

    if !terminated then
      if currentRet == "Void" then emit("ret void")
      else emit(s"ret ${llvm(currentRet)} ${zeroOf(currentRet)}")

    val ps = f.params.zipWithIndex.map((p, i) => s"${llvm(p.paramType)} %$i").mkString(", ")
    val out = new StringBuilder
    out.append(s"define ${llvm(currentRet)} @${f.name.name}($ps) {\nentry:\n")
    out.append(allocas.toString)
    out.append(sb.toString)
    out.append("}\n\n")
    out.toString

  private def stmt(n: ASTNode): Unit =
    if terminated then startBlock(newLabel("dead"))
    n match
      case d: Declare         => genDeclare(d)
      case a: Assign          => genAssign(a)
      case r: Return          => genReturn(r)
      case Block(stmts, _, _) => withScope(stmts.foreach(stmt))
      case i: If              => genIf(i)
      case w: While           => genWhile(w)

      case b: Break =>
        loops match
          case (_, brk) :: _ => branch(brk)
          case Nil           => error(b, "'break' outside of a loop")

      case c: Continue =>
        loops match
          case (cont, _) :: _ => branch(cont)
          case Nil            => error(c, "'continue' outside of a loop")

      case other =>
        val _ = expr(other, None)

  private def genDeclare(d: Declare): Unit =
    val name = d.ident.name
    val t = d.declType.getOrElse("Int64")
    checkSized(t, d)
    val init: Option[String] = d.init.map(e => coerce(expr(e, Some(t)), t, d))
    if name.nonEmpty then
      if scopes.head.contains(name) then error(d, s"variable '$name' is already declared")
      else
        tmpCounter += 1
        val ptr = s"%v.$name.$tmpCounter"
        scopes = scopes.head.updated(name, VarInfo(d.mut, ptr, t)) :: scopes.tail
        allocas.append(s"  $ptr = alloca ${llvm(t)}, align ${align(t)}\n")
        emit(s"store ${llvm(t)} ${init.getOrElse(zeroOf(t))}, ptr $ptr, align ${align(t)}")

  private def genAssign(a: Assign): Unit =
    genAddress(a.target) match
      case None =>
        val _ = expr(a.expr, None)
      case Some((ptr, t)) =>
        val v = expr(a.expr, Some(t))
        val value = coerce(v, t, a)
        if isAggregate(t) then
          // Materialize the value, then copy it into place with memcpy (value semantics).
          tmpCounter += 1
          val tmp = s"%v.copy.$tmpCounter"
          allocas.append(s"  $tmp = alloca ${llvm(t)}, align ${align(t)}\n")
          emit(s"store ${llvm(t)} $value, ptr $tmp, align ${align(t)}")
          emitCopy(ptr, tmp, t)
        else
          emit(s"store ${llvm(t)} $value, ptr $ptr, align ${align(t)}")

  private def genReturn(r: Return): Unit =
    r.expr match
      case None =>
        if currentRet != "Void" then error(r, "a non-Void function must return a value")
        emit("ret void")
      case Some(e) =>
        if currentRet == "Void" then
          error(r, "a Void function cannot return a value")
          val _ = expr(e, None)
          emit("ret void")
        else
          val v = expr(e, Some(currentRet))
          emit(s"ret ${llvm(currentRet)} ${coerce(v, currentRet, r)}")
    terminated = true

  private def genIf(i: If): Unit =
    val c = cond(i.cond)
    val thenL = newLabel("if.then")
    val endL  = newLabel("if.end")
    val elseL = if i.elseBody.isDefined then newLabel("if.else") else endL
    condBranch(c, thenL, elseL)

    startBlock(thenL)
    scoped(i.thenBody)
    branch(endL)

    i.elseBody.foreach { e =>
      startBlock(elseL)
      scoped(e)
      branch(endL)
    }

    startBlock(endL)

  private def genWhile(w: While): Unit =
    val condL = newLabel("while.cond")
    val bodyL = newLabel("while.body")
    val endL  = newLabel("while.end")

    branch(condL)
    startBlock(condL)
    val c = cond(w.cond)
    condBranch(c, bodyL, endL)

    startBlock(bodyL)
    loops = (condL, endL) :: loops
    scoped(w.body)
    loops = loops.tail
    branch(condL)

    startBlock(endL)

  private def cond(e: ASTNode): String =
    val v = expr(e, Some("Bool"))
    v.tpe match
      case "Bool" => v.value
      case t if isInt(t) =>
        val r = fresh()
        emit(s"$r = icmp ne ${llvm(t)} ${v.value}, 0")
        r
      case "String" =>
        val r = fresh()
        emit(s"$r = icmp ne ptr ${v.value}, null")
        r
      case _ =>
        error(e, s"condition must produce a value, got ${v.tpe}")
        "false"

  // ---- Addresses and values ----

  private def loadFrom(ptr: String, t: String): Typed =
    val r = fresh()
    emit(s"$r = load ${llvm(t)}, ptr $ptr, align ${align(t)}")
    Typed(r, t)

  // Address of an lvalue (Ident, FieldAccess, Subscript). Any other expression is
  // evaluated into a temporary, so `f().x` and `makePoint(1, 2).x` work as reads.
  private def genAddress(n: ASTNode): Option[(String, String)] = n match
    case Ident(name, _, _) =>
      lookup(name) match
        case Some(info) => Some((info.ptr, info.tpe))
        case None =>
          error(n, s"undefined variable '$name'")
          None

    case FieldAccess(base, field, _, _) =>
      genAddress(base) match
        case None => None
        case Some((bptr, bt)) =>
          structs.get(bt) match
            case None =>
              error(n, s"'.' requires a struct value, got $bt")
              None
            case Some(info) =>
              info.indexOf(field.name) match
                case None =>
                  error(field, s"struct '$bt' has no field '${field.name}'")
                  None
                case Some(idx) =>
                  val ft = info.fields(idx)._2
                  val r = fresh()
                  emit(s"$r = getelementptr inbounds nuw ${llvm(bt)}, ptr $bptr, i32 0, i32 $idx")
                  Some((r, ft))

    case Subscript(base, index, _, _) =>
      genAddress(base) match
        case None => None
        case Some((bptr, bt)) =>
          arrayParts(bt) match
            case None =>
              error(n, s"'[]' requires an array, got $bt")
              None
            case Some((len, et)) =>
              val iv = expr(index, Some("Int64"))
              val idx =
                if isInt(iv.tpe) then convert(iv, "Int64", index).value
                else
                  error(index, s"array index must be an integer, got ${iv.tpe}")
                  "0"
              val r = fresh()
              emit(s"$r = getelementptr [$len x ${llvm(et)}], ptr $bptr, i32 0, i64 $idx")
              Some((r, et))

    case other => spill(other)

  private def spill(n: ASTNode): Option[(String, String)] =
    val v = expr(n, None)
    if v.tpe == "Void" then
      error(n, "a Void value cannot be used here")
      None
    else
      tmpCounter += 1
      val ptr = s"%v.tmp.$tmpCounter"
      allocas.append(s"  $ptr = alloca ${llvm(v.tpe)}, align ${align(v.tpe)}\n")
      emit(s"store ${llvm(v.tpe)} ${v.value}, ptr $ptr, align ${align(v.tpe)}")
      Some((ptr, v.tpe))

  // ---- Type inference (no code emitted) ----

  private def inferType(n: ASTNode, expected: Option[String]): Option[String] = n match
    case _: IntLiteral                    => None
    case _: BoolLiteral                   => Some("Bool")
    case _: StringLiteral                 => Some("String")
    case Ident(name, _, _)                => lookup(name).map(_.tpe)
    case c: Cast                          => Some(c.targetType)
    case Call(Ident(name, _, _), _, _, _) => sigs.get(name).map(_.returnType)
    case FieldAccess(base, field, _, _) =>
      inferType(base, None).flatMap(t => structs.get(t)).flatMap(_.typeOf(field.name))
    case Subscript(base, _, _, _) =>
      inferType(base, None).flatMap(t => arrayParts(t)).map(_._2)
    case UnaryOp("!", _, _, _) => Some("Bool")
    case UnaryOp(_, e, _, _)   => inferType(e, expected)
    case BinOp(op, l, r, _, _) =>
      if op == "&&" || op == "||" || isCmp(op) then Some("Bool")
      else inferType(l, expected).orElse(inferType(r, expected))
    case _ => None

  private def dummy(expected: Option[String]): Typed =
    val t = expected.getOrElse("Int64")
    Typed(zeroOf(t), t)

  private def expr(n: ASTNode, expected: Option[String] = None): Typed = n match
    case IntLiteral(value, _, _) =>
      val t = expected.filter(isInt).getOrElse("Int64")
      Typed(intConst(value, t), t)

    case BoolLiteral(value, _, _) =>
      Typed(if value then "true" else "false", "Bool")

    case s: StringLiteral =>
      Typed(internString(s.value), "String")

    case _: Ident | _: FieldAccess | _: Subscript =>
      genAddress(n) match
        case Some((ptr, t)) => loadFrom(ptr, t)
        case None           => dummy(expected)

    case c: Cast =>
      val target = c.targetType
      val innerExpected = if isInt(target) then Some(target) else None
      convert(expr(c.expr, innerExpected), target, c)

    case UnaryOp("-", e, _, _) =>
      val v = expr(e, expected)
      if !isInt(v.tpe) then
        error(n, s"unary '-' requires an integer operand, got ${v.tpe}")
        dummy(expected.filter(isInt))
      else
        val r = fresh()
        emit(s"$r = sub ${llvm(v.tpe)} 0, ${v.value}")
        Typed(r, v.tpe)

    case UnaryOp("!", e, _, _) =>
      val b = asBool(expr(e, Some("Bool")), e)
      val r = fresh()
      emit(s"$r = xor i1 $b, true")
      Typed(r, "Bool")

    case UnaryOp(op, _, _, _) =>
      error(n, s"unknown unary operator '$op'")
      dummy(expected)

    case BinOp("&&", l, r, _, _) => genAnd(l, r)
    case BinOp("||", l, r, _, _) => genOr(l, r)
    case BinOp(op, l, r, _, _)   => genBinOp(op, l, r, n, expected)

    case Call(Ident(name, _, _), args, _, _) => genCall(name, args, n, expected)

    case Call(_, _, _, _) =>
      error(n, "callee must be a function name")
      dummy(expected)

    case _ =>
      error(n, s"cannot generate code for node '${n.kind}'")
      dummy(expected)

  // Only integer<->integer and Bool<->integer casts are allowed; aggregates never cast.
  private def convert(v: Typed, target: String, n: ASTNode): Typed =
    if isAggregate(v.tpe) || isAggregate(target) then
      error(n, s"cannot cast ${v.tpe} to $target")
      Typed(zeroOf(target), target)
    else if v.tpe == target then v
    else
      val from = v.tpe
      if isInt(from) && isInt(target) then
        val instr = if bits(target) > bits(from) then "sext" else "trunc"
        val r = fresh()
        emit(s"$r = $instr ${llvm(from)} ${v.value} to ${llvm(target)}")
        Typed(r, target)
      else if from == "Bool" && isInt(target) then
        val r = fresh()
        emit(s"$r = zext i1 ${v.value} to ${llvm(target)}")
        Typed(r, target)
      else if isInt(from) && target == "Bool" then
        val r = fresh()
        emit(s"$r = trunc ${llvm(from)} ${v.value} to i1")
        Typed(r, "Bool")
      else
        error(n, s"cannot cast $from to $target")
        Typed(zeroOf(target), target)

  private def genAnd(l: ASTNode, r: ASTNode): Typed =
    val a = asBool(expr(l, Some("Bool")), l)
    val rhsL = newLabel("and.rhs")
    val endL = newLabel("and.end")
    val lhsBlock = curBlock
    condBranch(a, rhsL, endL)
    startBlock(rhsL)
    val b = asBool(expr(r, Some("Bool")), r)
    val rhsEnd = curBlock
    branch(endL)
    startBlock(endL)
    val t = fresh()
    emit(s"$t = phi i1 [ false, %$lhsBlock ], [ $b, %$rhsEnd ]")
    Typed(t, "Bool")

  private def genOr(l: ASTNode, r: ASTNode): Typed =
    val a = asBool(expr(l, Some("Bool")), l)
    val rhsL = newLabel("or.rhs")
    val endL = newLabel("or.end")
    val lhsBlock = curBlock
    condBranch(a, endL, rhsL)
    startBlock(rhsL)
    val b = asBool(expr(r, Some("Bool")), r)
    val rhsEnd = curBlock
    branch(endL)
    startBlock(endL)
    val t = fresh()
    emit(s"$t = phi i1 [ true, %$lhsBlock ], [ $b, %$rhsEnd ]")
    Typed(t, "Bool")

  private def genBinOp(op: String, l: ASTNode, r: ASTNode, n: ASTNode, expected: Option[String]): Typed =
    val ctx = if isCmp(op) then None else expected.filter(isInt)
    val opTy = inferType(l, ctx).orElse(inferType(r, ctx)).orElse(ctx).getOrElse("Int64")
    val a = expr(l, Some(opTy))
    val b = expr(r, Some(opTy))
    if isAggregate(a.tpe) || isAggregate(b.tpe) then
      error(n, s"operator '$op' cannot be applied to structs or arrays")
      if isCmp(op) then Typed("false", "Bool") else dummy(ctx)
    else
      genScalarBinOp(op, a, b, opTy, n)

  private def genScalarBinOp(op: String, a: Typed, b: Typed, opTy: String, n: ASTNode): Typed =
    if op == "==" || op == "!=" then
      val pred = if op == "==" then "eq" else "ne"
      if a.tpe == "String" && b.tpe == "String" then
        ensureStrcmp()
        val c = fresh()
        emit(s"$c = call i32 @strcmp(ptr ${a.value}, ptr ${b.value})")
        val res = fresh()
        emit(s"$res = icmp $pred i32 $c, 0")
        Typed(res, "Bool")
      else
        val av = operandOf(a, opTy, n)
        val bv = operandOf(b, opTy, n)
        val res = fresh()
        emit(s"$res = icmp $pred ${llvm(opTy)} $av, $bv")
        Typed(res, "Bool")
    else if isCmp(op) then
      if !isInt(opTy) then
        error(n, s"operator '$op' requires integer operands, got $opTy")
        Typed("false", "Bool")
      else
        val av = operandOf(a, opTy, n)
        val bv = operandOf(b, opTy, n)
        val pred = op match
          case "<"  => "slt"
          case ">"  => "sgt"
          case "<=" => "sle"
          case _    => "sge"
        val res = fresh()
        emit(s"$res = icmp $pred ${llvm(opTy)} $av, $bv")
        Typed(res, "Bool")
    else
      val instr = op match
        case "+" => "add"
        case "-" => "sub"
        case "*" => "mul"
        case "/" => "sdiv"
        case _ =>
          error(n, s"unknown operator '$op'")
          "add"
      if !isInt(opTy) then
        error(n, s"operator '$op' requires integer operands, got $opTy")
        Typed(zeroOf(opTy), opTy)
      else
        val av = operandOf(a, opTy, n)
        val bv = operandOf(b, opTy, n)
        val res = fresh()
        emit(s"$res = $instr ${llvm(opTy)} $av, $bv")
        Typed(res, opTy)

  private def genCall(name: String, args: List[ASTNode], n: ASTNode, expected: Option[String]): Typed =
    val sigOpt = sigs.get(name)
    sigOpt match
      case None => error(n, s"call to undefined function '$name'")
      case Some(sig) =>
        if sig.paramTypes.size != args.size then
          error(n, s"function '$name' expects ${sig.paramTypes.size} argument(s), got ${args.size}")

    val vals = args.zipWithIndex.map { (a, i) =>
      val pt = sigOpt.flatMap(_.paramTypes.lift(i))
      val v = expr(a, pt)
      if isArray(v.tpe) then error(a, "arrays cannot be passed to functions")
      if sigOpt.exists(_.isExtern) && isStruct(v.tpe) then
        error(a, "structs cannot be passed to extern functions")
      pt match
        case Some(t) => Typed(coerce(v, t, a), t)
        case None    => v
    }
    val argStr = vals.map(v => s"${llvm(v.tpe)} ${v.value}").mkString(", ")
    val ret = sigOpt.map(_.returnType).getOrElse(expected.getOrElse("Int64"))

    if ret == "Void" then
      emit(s"call void @$name($argStr)")
      Typed("", "Void")
    else
      val r = fresh()
      emit(s"$r = call ${llvm(ret)} @$name($argStr)")
      Typed(r, ret)