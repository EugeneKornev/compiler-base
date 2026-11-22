class Parser(tokenList: List[Token]):
  var hasErrors = false

  private val tokens: Vector[Token] = tokenList.toVector
  private var pos = 0

  // Struct names are collected up front so they can be used before their definition.
  private val structNames: Set[String] =
    tokens.indices.iterator
      .filter(i => tokens(i).tokenType == TokenType.STRUCT && i + 1 < tokens.size && tokens(i + 1).tokenType == TokenType.IDENT)
      .map(i => tokens(i + 1).lexeme)
      .toSet
  private var seenStructs = Set[String]()

  private var scopes: List[Map[String, String]] = List(Map())
  private var loopDepth = 0
  private var currentRet: Option[String] = None

  private def fail(line: Int, column: Int, msg: String): Unit =
    hasErrors = true
    System.err.println(s"Error: line $line, column $column: $msg")

  private def failHere(msg: String): Unit =
    fail(current.line, current.column, msg)

  private def describe(t: Token): String =
    if t.lexeme.isEmpty then t.kind else s"'${t.lexeme}'"

  private def current: Token =
    if pos < tokens.size then tokens(pos) else tokens.last

  private def peekKind(offset: Int): String =
    val i = pos + offset
    (if i < tokens.size then tokens(i) else tokens.last).tokenType.kind

  private def at(kind: String): Boolean = current.tokenType.kind == kind

  private def advance(): Token =
    val t = current
    if pos < tokens.size - 1 then pos += 1
    t

  private def consume(expectedKinds: String*): Token =
    val t = current
    if expectedKinds.contains(t.tokenType.kind) then
      advance()
    else
      fail(t.line, t.column, s"expected ${expectedKinds.mkString(" or ")} but found ${describe(t)}")
      Token(TokenType.ERROR, "", t.line, t.column)

  private def synchronize(): Unit =
    while !at("SEMI") && !at("RBRACE") && !at("EOF") do advance()
    if at("SEMI") then advance()

  private def skipUntil(kinds: Set[String]): Unit =
    while !kinds.contains(current.tokenType.kind) && !at("EOF") do advance()

  private def expectSemi(): Unit =
    if at("SEMI") then advance()
    else
      failHere(s"expected ';' but found ${describe(current)}")
      synchronize()

  private def pushScope(): Unit = scopes = Map[String, String]() :: scopes
  private def popScope(): Unit = scopes = scopes.tail

  private def lookup(name: String): Option[String] =
    scopes.iterator.flatMap(_.get(name)).nextOption()

  private def declare(name: String, mut: String, line: Int, column: Int): Unit =
    if scopes.head.contains(name) then
      fail(line, column, s"variable '$name' is already declared in this scope")
    else
      scopes = scopes.head.updated(name, mut) :: scopes.tail

  def parseProgram(): Program =
    val line = current.line
    val col = current.column
    var decls = List[ASTNode]()

    while !at("EOF") do
      val startPos = pos
      current.tokenType.kind match
        case "EXTERN" => decls = decls :+ parseExternDeclaration()
        case "DEF"    => decls = decls :+ parseFuncDeclaration()
        case "STRUCT" => decls = decls :+ parseStructDeclaration()
        case _ =>
          failHere(s"expected 'def', 'extern' or 'struct' at top level but found ${describe(current)}")
          decls = decls :+ ErrorNode(current.line, current.column)
          skipToTopLevel()
      if pos == startPos then advance()

    val program = Program(decls, line, col)
    checkProgram(program)
    program

  private def skipToTopLevel(): Unit =
    while !at("DEF") && !at("EXTERN") && !at("STRUCT") && !at("EOF") do advance()

  private val TypeKinds = Set("INT8", "INT16", "INT32", "INT64", "BOOL", "STRING")

    // Parses a type: primitive | struct name, followed by any number of [N] suffixes.
  // The leftmost suffix is the outermost array: Int64[2][3] -> Array[2](Array[3](Int64)).
  // 'Void' is accepted only when voidOk is true (return position).
  private def parseTypeWith(voidOk: Boolean): String =
    val t = current
    val base: String =
      if TypeKinds.contains(t.tokenType.kind) then
        advance()
        t.lexeme
      else if t.tokenType.kind == "IDENT" then
        advance()
        if structNames.contains(t.lexeme) then t.lexeme
        else
          fail(t.line, t.column, s"unknown type '${t.lexeme}'")
          "Int64"
      else if at("VOID") then
        advance()
        if voidOk then "Void"
        else
          fail(t.line, t.column, "'Void' is only allowed as a return type")
          "Int64"
      else
        failHere(s"expected a type but found ${describe(current)}")
        "Int64"

    var dims = List[Long]()
    while at("LBRACKET") do
      advance()
      if at("INT") then
        val nt = advance()
        // grammar5 allows any INTEGER_LITERAL, including 0: [0 x T] is valid LLVM.
        // nt.value is None only when the literal overflows Int64 (lexer already reported it).
        nt.value match
          case Some(n) if n >= 0 => dims = dims :+ n
          case _ =>
            fail(nt.line, nt.column, "array size must be an integer literal that fits in Int64")
            dims = dims :+ 0L
      else
        failHere(s"expected array size but found ${describe(current)}")
        dims = dims :+ 0L
      if at("RBRACKET") then advance()
      else failHere(s"expected ']' but found ${describe(current)}")

    val safeBase =
      if base == "Void" && dims.nonEmpty then
        fail(t.line, t.column, "'Void' cannot be used as an array element type")
        "Int64"
      else base
    dims.foldRight(safeBase)((n, acc) => s"Array[$n]($acc)")

  private def parseReturnType(): Option[String] =
    if !at("COLON") then
      failHere(s"expected ':' before return type but found ${describe(current)}")
      None
    else
      advance()
      Some(parseTypeWith(voidOk = true))

  private case class Header(name: Ident, params: List[Param], returnType: Option[String], derailed: Boolean)

  private def parseHeader(): Header =
    val idToken = consume("IDENT")
    val name = Ident(idToken.lexeme, idToken.line, idToken.column)
    consume("LPAREN")
    var params = List[Param]()
    var seen = Set[String]()
    var ok = true
    var derailed = false

    def param(): Unit =
      val t = advance()
      if seen.contains(t.lexeme) then fail(t.line, t.column, s"duplicate parameter '${t.lexeme}'")
      seen += t.lexeme
      val ident = Ident(t.lexeme, t.line, t.column)
      if at("COLON") then
        advance()
        params = params :+ Param(ident, parseTypeWith(voidOk = false), t.line, t.column)
      else
        failHere(s"expected ':' after parameter '${t.lexeme}'")
        params = params :+ Param(ident, "Int64", t.line, t.column)
        derailed = true
        ok = false

    if at("IDENT") then
      param()
      while ok && at("COMMA") do
        advance()
        if at("IDENT") then param()
        else
          failHere(s"expected parameter name but found ${describe(current)}")
          ok = false
    else if !at("RPAREN") then
      failHere(s"expected parameter name or ')' but found ${describe(current)}")

    if derailed then Header(name, params, None, true)
    else
      consume("RPAREN")
      Header(name, params, parseReturnType(), false)

  private def parseExternDeclaration(): ASTNode =
    val extToken = advance()
    consume("DEF")
    val h = parseHeader()
    if h.derailed then synchronize()
    else expectSemi()
    ExternDecl(h.name, h.params, h.returnType, extToken.line, extToken.column)

  private def parseFuncDeclaration(): ASTNode =
    val defToken = advance()
    val h = parseHeader()

    if h.derailed then
      while !at("LBRACE") && !at("SEMI") && !at("DEF") && !at("EXTERN") && !at("STRUCT") && !at("EOF") do advance()
      if at("LBRACE") then
        advance()
        val empty = Block(Nil, current.line, current.column)
        var depth = 1
        while depth > 0 && !at("EOF") do
          if at("LBRACE") then depth += 1
          else if at("RBRACE") then depth -= 1
          advance()
        return FuncDecl(h.name, h.params, empty, None, defToken.line, defToken.column)
      else
        return FuncDecl(h.name, h.params, ErrorNode(current.line, current.column), None, defToken.line, defToken.column)

    if !at("LBRACE") then
      failHere(s"expected '{' before function body but found ${describe(current)}")
      val err = ErrorNode(current.line, current.column)
      synchronize()
      return FuncDecl(h.name, h.params, err, h.returnType, defToken.line, defToken.column)

    val savedScopes = scopes
    val savedLoop = loopDepth
    val savedRet = currentRet
    loopDepth = 0
    scopes = List(Map())
    currentRet = h.returnType

    val body = parseBlockWith(h.params.map(p => p.name -> "var").toMap)
    scopes = savedScopes
    loopDepth = savedLoop
    currentRet = savedRet

    if h.returnType.exists(_ != "Void") && !alwaysReturns(body) then
      fail(defToken.line, defToken.column, s"function '${h.name.name}' may finish without returning a value")
    FuncDecl(h.name, h.params, body, h.returnType, defToken.line, defToken.column)

  // struct Name { field: Type; ... }
  // Recovery: a missing ';' after a field is reported and parsing continues with the next
  // token; unexpected tokens inside the body are skipped until the closing '}'.
  private def parseStructDeclaration(): ASTNode =
    val structToken = advance()

    val name: Ident =
      if at("IDENT") then
        val t = advance()
        if !t.lexeme.head.isUpper then
          fail(t.line, t.column, s"struct name '${t.lexeme}' must start with an uppercase letter")
        if seenStructs.contains(t.lexeme) then
          fail(t.line, t.column, s"struct '${t.lexeme}' is already defined")
        else
          seenStructs += t.lexeme
        Ident(t.lexeme, t.line, t.column)
      else
        failHere(s"expected struct name but found ${describe(current)}")
        Ident("", current.line, current.column)

    if !at("LBRACE") then
      failHere(s"expected '{' after struct name but found ${describe(current)}")
      skipUntil(Set("LBRACE", "SEMI", "RBRACE", "DEF", "EXTERN", "STRUCT"))
    if !at("LBRACE") then
      return StructDecl(name, Nil, structToken.line, structToken.column)

    advance()
    var fields = List[Declare]()
    var seen = Set[String]()
    var skipping = false

    while !at("RBRACE") && !at("EOF") do
      if at("IDENT") then
        skipping = false
        val f = parseField()
        if seen.contains(f.ident.name) then
          fail(f.line, f.column, s"duplicate field '${f.ident.name}'")
        else
          seen += f.ident.name
        fields = fields :+ f
      else
        if !skipping then failHere(s"expected field declaration but found ${describe(current)}")
        skipping = true
        advance()

    if at("RBRACE") then advance()
    else failHere("expected '}' to close struct body")

    StructDecl(name, fields, structToken.line, structToken.column)

  private def parseField(): Declare =
    val t = advance()
    val ident = Ident(t.lexeme, t.line, t.column)
    var fieldType: Option[String] = Some("Int64")
    if at("COLON") then
      advance()
      fieldType = Some(parseTypeWith(voidOk = false))
    else
      failHere(s"expected ':' after field '${t.lexeme}' but found ${describe(current)}")
    if at("SEMI") then advance()
    else failHere(s"expected ';' after field '${t.lexeme}' but found ${describe(current)}")
    Declare("val", ident, None, t.line, t.column, fieldType)

  private case class Sig(arity: Int, returnType: Option[String])

  private def checkProgram(program: Program): Unit =
    var sigs = Map[String, Sig]()
    var hasMain = false
    program.elems.foreach {
      case d: ExternDecl =>
        if d.name.name.nonEmpty then
          if sigs.contains(d.name.name) then hasErrors = true
          else sigs = sigs.updated(d.name.name, Sig(d.params.size, d.returnType))
      case d: FuncDecl =>
        if d.name.name.nonEmpty then
          if sigs.contains(d.name.name) then hasErrors = true
          else sigs = sigs.updated(d.name.name, Sig(d.params.size, d.returnType))
          if d.name.name == "main" then hasMain = true
      case _ =>
    }
    if !hasMain then
      fail(program.line, program.column, "no 'main' function defined")

    // Calls must target a function name; Void calls may only be used as statements.
    def walk(n: ASTNode, isStmt: Boolean): Unit =
      n match
        case c: Call =>
          c.callee match
            case Ident(nm, _, _) =>
              sigs.get(nm) match
                case Some(sig) =>
                  if sig.arity != c.args.size then
                    fail(c.line, c.column, s"function '$nm' expects ${sig.arity} argument(s), got ${c.args.size}")
                  if !isStmt && sig.returnType.contains("Void") then
                    fail(c.line, c.column, s"Void function '$nm' used as a value")
                case None =>
                  fail(c.line, c.column, s"call to undefined function '$nm'")
            case _ =>
              fail(c.line, c.column, "callee must be a function name")
          c.elems.foreach(walk(_, false))
        case b: Block =>
          b.statements.foreach(walk(_, true))
        case i: If =>
          walk(i.cond, false)
          walk(i.thenBody, true)
          i.elseBody.foreach(walk(_, true))
        case w: While =>
          walk(w.cond, false)
          walk(w.body, true)
        case _ =>
          n.elems.foreach(walk(_, false))

    program.elems.foreach(walk(_, false))

  private def alwaysReturns(n: ASTNode): Boolean = n match
    case _: Return => true
    case b: Block  => b.statements.exists(alwaysReturns)
    case i: If     => i.elseBody.exists(e => alwaysReturns(i.thenBody) && alwaysReturns(e))
    case _         => false

  private def parseStatement(): ASTNode =
    current.tokenType.kind match
      case "VAR" | "VAL" => parseDeclare()
      case "RETURN"      => parseReturn()
      case "IF"          => parseIf()
      case "WHILE"       => parseWhile()
      case "BREAK"       => parseBreak()
      case "CONTINUE"    => parseContinue()
      case "LBRACE"      => parseBlock()
      case _             => parseExprOrAssign()

  private def parseScopedStatement(): ASTNode =
    if at("LBRACE") then parseBlock()
    else
      pushScope()
      val s = parseStatement()
      popScope()
      s

  private def parseBlock(): ASTNode = parseBlockWith(Map())

  private def parseBlockWith(initial: Map[String, String]): ASTNode =
    val lb = advance()
    scopes = initial :: scopes
    var stmts = List[ASTNode]()
    while !at("RBRACE") && !at("EOF") do
      val startPos = pos
      stmts = stmts :+ parseStatement()
      if pos == startPos then advance()
    popScope()
    if at("RBRACE") then advance()
    else failHere("expected '}' to close block")
    Block(stmts, lb.line, lb.column)

  private def parseIf(): ASTNode =
    val ifToken = advance()
    val cond =
      if at("LPAREN") then
        advance()
        val c = parseExpression()
        consume("RPAREN")
        c
      else
        failHere(s"expected '(' after 'if' but found ${describe(current)}")
        parseExpression()
        val err = ErrorNode(current.line, current.column)
        if at("RPAREN") then advance()
        err
    val thenBody = parseScopedStatement()
    val elseBody =
      if at("ELSE") then
        advance()
        Some(parseScopedStatement())
      else None
    If(cond, thenBody, elseBody, ifToken.line, ifToken.column)

  private def parseWhile(): ASTNode =
    val whileToken = advance()
    consume("LPAREN")
    val cond = parseExpression()
    consume("RPAREN")
    loopDepth += 1
    val body = parseScopedStatement()
    loopDepth -= 1
    While(cond, body, whileToken.line, whileToken.column)

  private def parseBreak(): ASTNode =
    val t = advance()
    if loopDepth == 0 then fail(t.line, t.column, "'break' outside of a loop")
    expectSemi()
    Break(t.line, t.column)

  private def parseContinue(): ASTNode =
    val t = advance()
    if loopDepth == 0 then fail(t.line, t.column, "'continue' outside of a loop")
    expectSemi()
    Continue(t.line, t.column)

  // val|var IDENT ':' Type [ '=' expr ] ';'
  // The type annotation is required; the initializer is optional (zero-initialized).
  private def parseDeclare(): ASTNode =
    val mutToken = advance()
    val mut = if mutToken.tokenType.kind == "VAR" then "var" else "val"

    val ident =
      if at("IDENT") then
        val t = advance()
        Ident(t.lexeme, t.line, t.column)
      else
        failHere(s"expected variable name but found ${describe(current)}")
        Ident("", current.line, current.column)

    var declType: Option[String] = None
    if at("COLON") then
      advance()
      declType = Some(parseTypeWith(voidOk = false))
    else
      failHere(s"variable '${ident.name}' needs a type annotation")

    var init: Option[ASTNode] = None
    if at("ASSIGN") then
      advance()
      init = Some(parseExpression())

    expectSemi()
    if ident.name.nonEmpty then declare(ident.name, mut, ident.line, ident.column)
    Declare(mut, ident, init, mutToken.line, mutToken.column, declType)

  // Parses an expression; if followed by '=', it becomes an assignment to an lvalue.
  private def parseExprOrAssign(): ASTNode =
    val expr = parseExpression()
    if at("ASSIGN") then
      val eq = advance()
      checkAssignTarget(expr)
      val rhs = parseExpression()
      expectSemi()
      Assign(expr, rhs, eq.line, eq.column)
    else
      expectSemi()
      expr

  private def lvalueRoot(n: ASTNode): Option[Ident] = n match
    case id: Ident               => Some(id)
    case FieldAccess(b, _, _, _) => lvalueRoot(b)
    case Subscript(b, _, _, _)   => lvalueRoot(b)
    case _                       => None

  private def checkAssignTarget(target: ASTNode): Unit =
    lvalueRoot(target) match
      case None =>
        fail(target.line, target.column, "invalid assignment target")
      case Some(root) =>
        lookup(root.name) match
          case Some("val") => fail(root.line, root.column, s"cannot assign to immutable variable '${root.name}'")
          case _           => ()

  private def parseReturn(): ASTNode =
    val retToken = consume("RETURN")
    val isVoid = currentRet.contains("Void")

    if at("SEMI") then
      advance()
      if !isVoid then fail(retToken.line, retToken.column, "missing return value")
      Return(None, retToken.line, retToken.column)
    else
      val expr = parseExpression()
      expectSemi()
      if isVoid then fail(retToken.line, retToken.column, "a Void function cannot return a value")
      Return(Some(expr), retToken.line, retToken.column)

  private def parseExpression(): ASTNode = parseOr()

  private def leftAssoc(ops: Set[String])(operand: () => ASTNode): ASTNode =
    var left = operand()
    while ops.contains(current.tokenType.kind) do
      val opToken = advance()
      val right = operand()
      left = BinOp(opToken.lexeme, left, right, opToken.line, opToken.column)
    left

  private def parseOr(): ASTNode =
    leftAssoc(Set("OR"))(() => parseAnd())

  private def parseAnd(): ASTNode =
    leftAssoc(Set("AND"))(() => parseEquality())

  private def parseEquality(): ASTNode =
    leftAssoc(Set("EQ", "NE"))(() => parseRelational())

  private def parseRelational(): ASTNode =
    leftAssoc(Set("LT", "GT", "LE", "GE"))(() => parseAdditive())

  private def parseAdditive(): ASTNode =
    leftAssoc(Set("PLUS", "MINUS"))(() => parseMultiplicative())

  private def parseMultiplicative(): ASTNode =
    leftAssoc(Set("MULT", "DIV"))(() => parseUnary())

  private def parseUnary(): ASTNode =
    if at("NOT") || at("MINUS") then
      val opToken = advance()
      val expr = parseUnary()
      UnaryOp(opToken.lexeme, expr, opToken.line, opToken.column)
    else
      parsePostfix()

  // primary { '(' args ')' | '.' IDENT | '[' expr ']' }, left to right.
  // Field names after '.' are not variable references and are not scope-checked.
  private def parsePostfix(): ASTNode =
    var calleeOk = at("IDENT") && peekKind(1) == "LPAREN"
    var left: ASTNode =
      if calleeOk then
        val t = advance()
        Ident(t.lexeme, t.line, t.column)
      else parsePrimary()

    while at("LPAREN") || at("DOT") || at("LBRACKET") do
      current.tokenType.kind match
        case "LPAREN" =>
          val lp = advance()
          if !calleeOk then
            fail(lp.line, lp.column, "callee must be a function name")
          var args = List[ASTNode]()
          if !at("RPAREN") then
            args = args :+ parseExpression()
            while at("COMMA") do
              advance()
              args = args :+ parseExpression()
          if at("RPAREN") then advance()
          else failHere(s"expected ')' but found ${describe(current)}")
          left = Call(left, args, lp.line, lp.column)
          calleeOk = false

        case "DOT" =>
          val dot = advance()
          calleeOk = false
          if at("IDENT") then
            val nameTok = advance()
            left = FieldAccess(left, Ident(nameTok.lexeme, nameTok.line, nameTok.column), dot.line, dot.column)
          else
            failHere(s"expected a field name after '.' but found ${describe(current)}")
            left = FieldAccess(left, Ident("", current.line, current.column), dot.line, dot.column)

        case _ =>
          val lb = advance()
          calleeOk = false
          val index = parseExpression()
          if at("RBRACKET") then advance()
          else failHere(s"expected ']' but found ${describe(current)}")
          left = Subscript(left, index, lb.line, lb.column)
    left

  private def parsePrimary(): ASTNode =
    val t = current
    t.tokenType.kind match
      case "INT" =>
        advance()
        IntLiteral(t.lexeme, t.line, t.column)
      case "TRUE" =>
        advance()
        BoolLiteral(true, t.line, t.column)
      case "FALSE" =>
        advance()
        BoolLiteral(false, t.line, t.column)
      case "STR" =>
        advance()
        StringLiteral(t.lexeme, t.line, t.column)
      case "CAST" =>
        advance()
        parseCastRest(t)
      case "IDENT" =>
        advance()
        if lookup(t.lexeme).isEmpty then
          fail(t.line, t.column, s"undefined variable '${t.lexeme}'")
        Ident(t.lexeme, t.line, t.column)
      case "LPAREN" =>
        advance()
        val expr = parseExpression()
        if at("RPAREN") then advance()
        else failHere(s"expected ')' but found ${describe(current)}")
        expr
      case _ =>
        failHere(s"expected an expression but found ${describe(t)}")
        ErrorNode(t.line, t.column)

  private def parseCastRest(castToken: Token): ASTNode =
    if !at("LT") then
      failHere("expected '<' after 'cast'")
      while !at("SEMI") && !at("RBRACE") && !at("EOF") do advance()
      val err = ErrorNode(current.line, current.column)
      if at("SEMI") then advance()
      Cast(err, "Int64", castToken.line, castToken.column)
    else
      advance()
      val ty = parseTypeWith(voidOk = false)
      if at("GT") then advance()
      else failHere(s"expected '>' after cast type but found ${describe(current)}")
      if at("LPAREN") then advance()
      else failHere(s"expected '(' after cast<...> but found ${describe(current)}")
      val inner = parseExpression()
      if at("RPAREN") then advance()
      else failHere(s"expected ')' after cast operand but found ${describe(current)}")
      Cast(inner, ty, castToken.line, castToken.column)