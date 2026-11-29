int solve(int a, int b) {
    unsigned x = (unsigned) a ^ (unsigned) b;
    int c = 0;
    while (x) { x &= x - 1; c++; }
    return c;
}
