package com.caissa.engine.uci;

/**
 * Parsed arguments of a UCI "go" command. A value of zero means the field was
 * not supplied.
 */
final class GoParams {
    int depth;
    long moveTimeMillis;
    long nodes;
    long whiteTimeMillis;
    long blackTimeMillis;
    long whiteIncrementMillis;
    long blackIncrementMillis;
    int movesToGo;
    boolean infinite;
}
