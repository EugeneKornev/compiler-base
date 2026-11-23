class CodeGen:
  var hasErrors = false

  private case class VarInfo(mut: String, ptr: String, tpe: String)
  private case class Typed(value: String, tpe: String)
  private case class Sig(paramTypes: List[String], returnType: String)

  private val sb = new StringBuilder
  private val allocas = new StringBuilder
  private val globals = new StringBuilder
  private val extraDecls = new StringBuilder

  private var tmpCounter = 0
  private var labelCounter = 0
  private var stringCounter = 0
  private var stringPool: Map[String, String] = Map()
  private var strcmpDeclared = false

  private var scopes: List[Map[String, VarInfo]] = List(Map())
  private var loops: List[(String, String)] = Nil
  private var terminated = false
  private var curBlock = "entry"
  private var currentRet: String = "Int64"
  private var sigs: Map[String, Sig] = Map()

  // ---------------------------------------------------------------- types

  private val IntTypes = Set("Int8", "Int16", "Int32", "Int64")
  private val CmpOps = Set("==", "!=", "<", ">", "<=", ">=")

  private def isInt(t: String): Boolean = IntTypes.contains(t)
  private def isCmp(op: String): Boolean = CmpOps.contains(op)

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
    case _        => "i64"

  private def align(t: String): Int = t match
    case "Int8" | "Bool" => 1
    case "Int16"         => 2
    case "Int32"         => 4
    case _               => 8

  private def zeroOf(t: String): String = t match
    case "Bool"   => "false"
    case "String" => "null"
    case _        => "0"

  /** Wrap an integer literal into the signed range of its context type. */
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

  // ---------------------------------------------------------------- helpers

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

  /** Value usable under `target`; reports a type error and yields a dummy otherwise. */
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

  // ---------------------------------------------------------------- strings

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

  // ---------------------------------------------------------------- module

  def generate(program: Program): String =
    sigs = Map()
    program.elems.foreach {
      case e: ExternDecl =>
        sigs = sigs.updated(e.name.name, Sig(e.params.map(_.paramType), e.returnType.getOrElse("Int64")))
      case f: FuncDecl =>
        sigs = sigs.updated(f.name.name, Sig(f.params.map(_.paramType), f.returnType.getOrElse("Int64")))
      case _ =>
    }

    globals.clear()
    extraDecls.clear()
    stringCounter = 0
    stringPool = Map()
    strcmpDeclared = false

    val body = new StringBuilder
    program.elems.foreach {
      case e: ExternDecl => body.append(genExtern(e))
      case f: FuncDecl   => body.append(genFunc(f))
      case other         => error(other, s"unexpected top-level node '${other.kind}'")
    }

    val out = new StringBuilder
    out.append("; ModuleID = 'spl'\n")
    out.append("source_filename = \"spl\"\n")
    out.append("target datalayout = \"e-m:e-p270:32:32-p271:32:32-p272:64:64-i64:64-i128:128-f80:128-n8:16:32:64-S128\"\n")
    out.append("target triple = \"x86_64-unknown-linux-gnu\"\n\n")
    if globals.length > 0 then out.append(globals.toString).append('\n')
    if extraDecls.length > 0 then out.append(extraDecls.toString).append('\n')
    out.append(body.toString)
    out.toString

  private def genExtern(e: ExternDecl): String =
    val ret = llvm(e.returnType.getOrElse("Int64"))
    val ps = e.params.map(p => llvm(p.paramType)).mkString(", ")
    s"declare $ret @${e.name.name}($ps)\n\n"

  private def genFunc(f: FuncDecl): String =
    sb.clear()
    allocas.clear()
    scopes = List(Map())
    loops = Nil
    terminated = false
    curBlock = "entry"
    currentRet = f.returnType.getOrElse("Int64")

    f.params.zipWithIndex.foreach { (p, i) =>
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

  // ---------------------------------------------------------------- statements

  private def stmt(n: ASTNode): Unit =
    if terminated then startBlock(newLabel("dead"))
    n match
      case d: Declare =>
        val name = d.ident match
          case Ident(nm, _, _) => nm
          case other =>
            error(other, "invalid declaration target")
            ""
        val t = d.declType.getOrElse("Int64")
        val v = expr(d.expr, Some(t))
        if name.nonEmpty then
          if scopes.head.contains(name) then error(d, s"variable '$name' is already declared")
          else
            tmpCounter += 1
            val ptr = s"%v.$name.$tmpCounter"
            scopes = scopes.head.updated(name, VarInfo(d.mut, ptr, t)) :: scopes.tail
            allocas.append(s"  $ptr = alloca ${llvm(t)}, align ${align(t)}\n")
            emit(s"store ${llvm(t)} ${coerce(v, t, d)}, ptr $ptr, align ${align(t)}")

      case a: Assign =>
        a.ident match
          case Ident(name, _, _) =>
            lookup(name) match
              case None =>
                error(a, s"assignment to undeclared variable '$name'")
                val _ = expr(a.expr, None)
              case Some(info) =>
                if info.mut == "val" then error(a, s"cannot assign to immutable variable '$name'")
                val v = expr(a.expr, Some(info.tpe))
                val value = coerce(v, info.tpe, a)
                emit(s"store ${llvm(info.tpe)} $value, ptr ${info.ptr}, align ${align(info.tpe)}")
          case other =>
            error(other, "invalid assignment target")
            val _ = expr(a.expr, None)

      case r: Return =>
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

  /** Grammar 4 conditions are Bool (i1) and branch directly. */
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

  // ---------------------------------------------------------------- expressions

  /** Type of an expression without emitting code; None = untyped integer literal. */
  private def inferType(n: ASTNode, expected: Option[String]): Option[String] = n match
    case _: IntLiteral                    => None
    case _: BoolLiteral                   => Some("Bool")
    case _: StringLiteral                 => Some("String")
    case Ident(name, _, _)                => lookup(name).map(_.tpe)
    case c: Cast                          => Some(c.targetType)
    case Call(Ident(name, _, _), _, _, _) => sigs.get(name).map(_.returnType)
    case UnaryOp("!", _, _, _)            => Some("Bool")
    case UnaryOp(_, e, _, _)              => inferType(e, expected)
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

    case Ident(name, _, _) =>
      lookup(name) match
        case Some(info) =>
          val r = fresh()
          emit(s"$r = load ${llvm(info.tpe)}, ptr ${info.ptr}, align ${align(info.tpe)}")
          Typed(r, info.tpe)
        case None =>
          error(n, s"undefined variable '$name'")
          dummy(expected)

    case c: Cast =>
      val target = c.targetType
      // An untyped integer literal adopts the cast target directly (no instruction).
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
      error(n, "callee must be an identifier")
      dummy(expected)

    case _ =>
      error(n, s"cannot generate code for node '${n.kind}'")
      dummy(expected)

  private def convert(v: Typed, target: String, n: ASTNode): Typed =
    if v.tpe == target then v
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
    // Comparison results are Bool, but their operands must NOT inherit that context.
    val ctx = if isCmp(op) then None else expected.filter(isInt)
    val opTy = inferType(l, ctx).orElse(inferType(r, ctx)).orElse(ctx).getOrElse("Int64")
    val a = expr(l, Some(opTy))
    val b = expr(r, Some(opTy))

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