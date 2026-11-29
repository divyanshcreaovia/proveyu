int solve(int a, int b) {
    unsigned x = (unsigned) a, y = (unsigned) b;
    while (y) {
        unsigned carry = (x & y) << 1;
        x ^= y;
        y = carry;
    }
    return (int) x;
}
