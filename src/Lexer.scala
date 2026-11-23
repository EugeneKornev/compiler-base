class Lexer(source: String):
  private var pos = 0
  private var line = 1
  private var col = 1
  var hasErrors: Boolean = false

  private val keywords: Map[String, TokenType] = Map(
    "val" -> TokenType.VAL,
    "var" -> TokenType.VAR,
    "return" -> TokenType.RETURN,
    "if" -> TokenType.IF,
    "else" -> TokenType.ELSE,
    "while" -> TokenType.WHILE,
    "break" -> TokenType.BREAK,
    "continue" -> TokenType.CONTINUE,
    "true" -> TokenType.TRUE,
    "false" -> TokenType.FALSE,
    "def" -> TokenType.DEF,
    "extern" -> TokenType.EXTERN,
    "cast" -> TokenType.CAST,
    "Int8" -> TokenType.INT8,
    "Int16" -> TokenType.INT16,
    "Int32" -> TokenType.INT32,
    "Int64" -> TokenType.INT64,
    "Bool" -> TokenType.BOOL,
    "String" -> TokenType.STRING,
    "Void" -> TokenType.VOID
  )

  def nextToken(): Token =
    val commentError = skipWhitespaceAndComments()
    if commentError.isDefined then
      hasErrors = true
      return commentError.get

    if isAtEnd() then
      return Token(TokenType.EOF, "", line, col)

    val startCol = col
    val c = eatToken()

    c match
      case '+' => makeToken(TokenType.PLUS, "+", startCol)
      case '-' => makeToken(TokenType.MINUS, "-", startCol)
      case '*' => makeToken(TokenType.STAR, "*", startCol)
      case '/' => makeToken(TokenType.SLASH, "/", startCol)
      case '(' => makeToken(TokenType.LPAREN, "(", startCol)
      case ')' => makeToken(TokenType.RPAREN, ")", startCol)
      case '{' => makeToken(TokenType.LBRACE, "{", startCol)
      case '}' => makeToken(TokenType.RBRACE, "}", startCol)
      case ';' => makeToken(TokenType.SEMICOLON, ";", startCol)
      case ',' => makeToken(TokenType.COMMA, ",", startCol)
      case ':' => makeToken(TokenType.COLON, ":", startCol)
      case '"' => lexString(startCol)

      case '=' =>
        if matchChar('=') then makeToken(TokenType.EQ, "==", startCol)
        else makeToken(TokenType.ASSIGN, "=", startCol)
      case '!' =>
        if matchChar('=') then makeToken(TokenType.NE, "!=", startCol)
        else makeToken(TokenType.NOT, "!", startCol)
      case '<' =>
        if matchChar('=') then makeToken(TokenType.LE, "<=", startCol)
        else makeToken(TokenType.LT, "<", startCol)
      case '>' =>
        if matchChar('=') then makeToken(TokenType.GE, ">=", startCol)
        else makeToken(TokenType.GT, ">", startCol)
      case '&' =>
        if matchChar('&') then makeToken(TokenType.AND, "&&", startCol)
        else errorToken("&", startCol)
      case '|' =>
        if matchChar('|') then makeToken(TokenType.OR, "||", startCol)
        else errorToken("|", startCol)

      case '0' =>
        makeToken(TokenType.INT_LITERAL, "0", startCol, Some(0L))

      case d if d >= '1' && d <= '9' =>
        lexNumber(d, startCol)

      case a if isAlpha(a) =>
        lexIdentifier(a, startCol)

      case _ =>
        errorToken(c.toString, startCol)

  private def errorToken(lexeme: String, startCol: Int): Token =
    hasErrors = true
    Token(TokenType.ERROR, lexeme, line, startCol, errorMessage = Some(s"Invalid character: '$lexeme'"))

  private def stringError(startLine: Int, startCol: Int, msg: String): Token =
    hasErrors = true
    Token(TokenType.ERROR, "\"", startLine, startCol, errorMessage = Some(msg))

  // Consumes everything up to EOF, keeping line/column bookkeeping correct.
  private def skipToEnd(): Unit =
    while !isAtEnd() do
      if eatToken() == '\n' then
        line += 1
        col = 1

  // The opening quote has already been consumed; startCol is its column.
  private def lexString(startCol: Int): Token =
    val startLine = line
    val sb = StringBuilder()
    var result: Option[Token] = None

    while result.isEmpty do
      if isAtEnd() || peek() == '\n' then
        // Unterminated: ONE error token, the rest of the input is swallowed.
        skipToEnd()
        result = Some(stringError(startLine, startCol, "Unterminated string literal"))
      else
        val ch = eatToken()
        if ch == '"' then
          result = Some(Token(TokenType.STR, sb.toString, startLine, startCol))
        else if ch == '\\' then
          val decoded: Option[Char] = peek() match
            case 'n'  => Some('\n')
            case 't'  => Some('\t')
            case '\\' => Some('\\')
            case '"'  => Some('"')
            case _    => None
          decoded match
            case Some(e) =>
              eatToken()
              sb.append(e)
            case None =>
              // Resume scanning right after the backslash.
              result = Some(stringError(startLine, startCol, "Invalid escape sequence"))
        else
          sb.append(ch)

    result.get

  private def lexNumber(firstChar: Char, startCol: Int): Token =
    val sb = StringBuilder(firstChar.toString)
    while !isAtEnd() && peek().isDigit do
      sb.append(eatToken())

    val text = sb.toString
    val parsedValue = try
      Some(text.toLong)
    catch
      case _: NumberFormatException =>
        hasErrors = true
        None

    makeToken(TokenType.INT_LITERAL, text, startCol, parsedValue)

  private def lexIdentifier(firstChar: Char, startCol: Int): Token =
    val sb = StringBuilder(firstChar.toString)
    while !isAtEnd() && isAlphaNumeric(peek()) do
      sb.append(eatToken())

    val text = sb.toString
    val tokenType = keywords.getOrElse(text, TokenType.IDENT)
    makeToken(tokenType, text, startCol)

  @scala.annotation.tailrec
  private def skipWhitespaceAndComments(): Option[Token] =
    if isAtEnd() then return None

    peek() match
      case ' ' | '\t' | '\r' =>
        eatToken()
        skipWhitespaceAndComments()

      case '\n' =>
        eatToken()
        line += 1
        col = 1
        skipWhitespaceAndComments()

      case '/' if peekNext() == '/' =>
        while !isAtEnd() && peek() != '\n' do
          eatToken()
        skipWhitespaceAndComments()

      case '/' if peekNext() == '*' =>
        val startLine = line
        val startCol = col
        eatToken()
        eatToken()
        var closed = false
        while !isAtEnd() && !closed do
          if peek() == '\n' then
            eatToken()
            line += 1
            col = 1
          else if peek() == '*' && peekNext() == '/' then
            eatToken()
            eatToken()
            closed = true
          else
            eatToken()

        if !closed then
          Some(Token(TokenType.ERROR, "/*", startLine, startCol, errorMessage = Some("Unterminated block comment")))
        else
          skipWhitespaceAndComments()

      case _ => None

  private def isAtEnd(): Boolean = pos >= source.length
  private def peek(): Char = if isAtEnd() then '\u0000' else source.charAt(pos)
  private def peekNext(): Char = if pos + 1 >= source.length then '\u0000' else source.charAt(pos + 1)

  private def eatToken(): Char =
    val c = source.charAt(pos)
    pos += 1
    col += 1
    c

  private def matchChar(expected: Char): Boolean =
    if !isAtEnd() && source.charAt(pos) == expected then
      eatToken()
      true
    else false

  private def isAlpha(c: Char): Boolean = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || c == '_'
  private def isAlphaNumeric(c: Char): Boolean = isAlpha(c) || (c >= '0' && c <= '9')

  private def makeToken(tpe: TokenType, lexeme: String, startCol: Int, value: Option[Long] = None): Token =
    Token(tpe, lexeme, line, startCol, value)