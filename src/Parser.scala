class Parser(tokenList: List[Token]):
  var hasErrors = false

  private val tokens: Vector[Token] = tokenList.toVector
  private var pos = 0

  private var scopes: List[Map[String, String]] = List(Map())
  private var loopDepth = 0
  // Declared return type of the function being parsed (None: unknown/invalid).
  private var currentRet: Option[String] = None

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
      hasErrors = true
      Token(TokenType.ERROR, "", t.line, t.column)

  private def synchronize(): Unit =
    while !at("SEMI") && !at("RBRACE") && !at("EOF") do advance()
    if at("SEMI") then advance()

  private def expectSemi(): Unit =
    if at("SEMI") then advance()
    else
      hasErrors = true
      synchronize()

  private def pushScope(): Unit = scopes = Map[String, String]() :: scopes
  private def popScope(): Unit = scopes = scopes.tail

  private def lookup(name: String): Option[String] =
    scopes.iterator.flatMap(_.get(name)).nextOption()

  private def declare(name: String, mut: String): Unit =
    if scopes.head.contains(name) then hasErrors = true
    else scopes = scopes.head.updated(name, mut) :: scopes.tail

  def parseProgram(): Program =
    val line = current.line
    val col = current.column
    var decls = List[ASTNode]()

    while !at("EOF") do
      val startPos = pos
      current.tokenType.kind match
        case "EXTERN" => decls = decls :+ parseExternDeclaration()
        case "DEF"    => decls = decls :+ parseFuncDeclaration()
        case _ =>
          hasErrors = true
          decls = decls :+ ErrorNode(current.line, current.column)
          skipToTopLevel()
      if pos == startPos then advance()

    val program = Program(decls, line, col)
    checkProgram(program)
    program

  private def skipToTopLevel(): Unit =
    while !at("DEF") && !at("EXTERN") && !at("EOF") do advance()


  private val TypeKinds = Set("INT8", "INT16", "INT32", "INT64", "BOOL", "STRING")

  // `type` production: never accepts Void. A stray Void token is consumed (so
  // that recovery points land after it) and reported; the placeholder type is Int64.
  private def parseType(): String =
    val t = current
    if TypeKinds.contains(t.tokenType.kind) then
      advance()
      t.lexeme
    else
      hasErrors = true
      if at("VOID") then advance()
      "Int64"

  // `: returnType` after the parameter list. None when missing/invalid.
  private def parseReturnType(): Option[String] =
    if !at("COLON") then
      hasErrors = true
      None
    else
      advance()
      if at("VOID") then
        advance()
        Some("Void")
      else if TypeKinds.contains(current.tokenType.kind) then
        Some(advance().lexeme)
      else
        hasErrors = true
        None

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
      if seen.contains(t.lexeme) then hasErrors = true
      seen += t.lexeme
      val ident = Ident(t.lexeme, t.line, t.column)
      if at("COLON") then
        advance()
        params = params :+ Param(ident, parseType(), t.line, t.column)
      else
        // Missing parameter type: the rest of the header is abandoned.
        hasErrors = true
        params = params :+ Param(ident, "Int64", t.line, t.column)
        derailed = true
        ok = false

    if at("IDENT") then
      param()
      while ok && at("COMMA") do
        advance()
        if at("IDENT") then param()
        else
          hasErrors = true
          ok = false
    else if !at("RPAREN") then
      hasErrors = true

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
      // Skip to the opening brace; the body is dropped as an EMPTY block
      // positioned at the first token after '{', then skipped to its match.
      while !at("LBRACE") && !at("SEMI") && !at("DEF") && !at("EXTERN") && !at("EOF") do advance()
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
      hasErrors = true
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

    // Only known non-Void functions must return on every path.
    if h.returnType.exists(_ != "Void") && !alwaysReturns(body) then hasErrors = true
    FuncDecl(h.name, h.params, body, h.returnType, defToken.line, defToken.column)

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
    if !hasMain then hasErrors = true

    // isStmt: the node sits in statement position (direct child of a Block or the
    // body of an if/while), so a Void call is allowed. Everywhere else is a value context.
    def walk(n: ASTNode, isStmt: Boolean): Unit =
      n match
        case c: Call =>
          c.callee match
            case Ident(nm, _, _) =>
              sigs.get(nm) match
                case Some(sig) =>
                  if sig.arity != c.args.size then hasErrors = true
                  if !isStmt && sig.returnType.contains("Void") then hasErrors = true
                case None => hasErrors = true
            case _ => hasErrors = true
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
      case "IDENT" if peekKind(1) == "ASSIGN" => parseAssign()
      case _             => parseExprStmt()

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
    if at("RBRACE") then advance() else hasErrors = true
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
        hasErrors = true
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
    if loopDepth == 0 then hasErrors = true
    expectSemi()
    Break(t.line, t.column)

  private def parseContinue(): ASTNode =
    val t = advance()
    if loopDepth == 0 then hasErrors = true
    expectSemi()
    Continue(t.line, t.column)

  private def parseDeclare(): ASTNode =
    val mutToken = advance()
    val mut = if mutToken.tokenType.kind == "VAR" then "var" else "val"
    val idToken = consume("IDENT")
    val ident = Ident(idToken.lexeme, idToken.line, idToken.column)

    def register(): Unit =
      if idToken.lexeme.nonEmpty then declare(idToken.lexeme, mut)

    // Mandatory `: Type` annotation.
    var declType: Option[String] = None
    if at("COLON") then
      advance()
      declType = Some(parseType())
    else
      hasErrors = true

    if !at("ASSIGN") then
      hasErrors = true
      val error = ErrorNode(current.line, current.column)
      synchronize()
      register()
      return Declare(mut, ident, error, mutToken.line, mutToken.column, declType)

    consume("ASSIGN")

    if at("SEMI") || at("RBRACE") || at("EOF") then
      hasErrors = true
      val error = ErrorNode(current.line, current.column)
      if at("SEMI") then advance()
      register()
      return Declare(mut, ident, error, mutToken.line, mutToken.column, declType)

    val expr = parseExpression()
    expectSemi()
    register()
    Declare(mut, ident, expr, mutToken.line, mutToken.column, declType)

  private def parseAssign(): ASTNode =
    val idToken = consume("IDENT")

    lookup(idToken.lexeme) match
      case None        => hasErrors = true
      case Some("val") => hasErrors = true
      case _           =>

    val ident = Ident(idToken.lexeme, idToken.line, idToken.column)
    val eqToken = consume("ASSIGN")
    val expr = parseExpression()
    expectSemi()
    Assign(ident, expr, eqToken.line, eqToken.column)

  private def parseReturn(): ASTNode =
    val retToken = consume("RETURN")
    val isVoid = currentRet.contains("Void")

    if at("SEMI") then
      advance()
      // Bare `return;` is only legal in Void functions.
      if !isVoid then hasErrors = true
      Return(None, retToken.line, retToken.column)
    else
      val expr = parseExpression()
      expectSemi()
      // `return expr;` is illegal in Void functions.
      if isVoid then hasErrors = true
      Return(Some(expr), retToken.line, retToken.column)

  private def parseExprStmt(): ASTNode =
    val expr = parseExpression()
    expectSemi()
    expr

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
      parseCall()

  private def parseCall(): ASTNode =
    var calleeValid = true
    var left: ASTNode =
      if at("IDENT") && peekKind(1) == "LPAREN" then

        val t = advance()
        Ident(t.lexeme, t.line, t.column)
      else
        calleeValid = !at("LPAREN") && !at("INT") && !at("TRUE") && !at("FALSE") && !at("STR") && !at("CAST")
        parsePrimary()

    while at("LPAREN") do
      val lp = advance()
      if !calleeValid then hasErrors = true
      var args = List[ASTNode]()
      if !at("RPAREN") then
        args = args :+ parseExpression()
        while at("COMMA") do
          advance()
          args = args :+ parseExpression()
      if at("RPAREN") then advance() else hasErrors = true
      left = Call(left, args, lp.line, lp.column)
      calleeValid = false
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
        if lookup(t.lexeme).isEmpty then hasErrors = true
        Ident(t.lexeme, t.line, t.column)
      case "LPAREN" =>
        advance()
        val expr = parseExpression()
        if at("RPAREN") then
          advance()
          expr
        else
          hasErrors = true
          ErrorNode(current.line, current.column)
      case _ =>
        hasErrors = true
        ErrorNode(t.line, t.column)

  // After `cast`: expects `<Type>(expr)`. On a missing `<`, the Cast keeps a single
  // Error child positioned at the synchronization point (the next ; } or EOF);
  // a following `;` is consumed.
  private def parseCastRest(castToken: Token): ASTNode =
    if !at("LT") then
      hasErrors = true
      while !at("SEMI") && !at("RBRACE") && !at("EOF") do advance()
      val err = ErrorNode(current.line, current.column)
      if at("SEMI") then advance()
      Cast(err, "Int64", castToken.line, castToken.column)
    else
      advance()
      val ty = parseType()
      if at("GT") then advance() else hasErrors = true
      if at("LPAREN") then advance() else hasErrors = true
      val inner = parseExpression()
      if at("RPAREN") then advance() else hasErrors = true
      Cast(inner, ty, castToken.line, castToken.column)