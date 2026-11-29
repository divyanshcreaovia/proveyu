static int nxt(int n) {
    int s = 0;
    for (; n; n /= 10) s += (n % 10) * (n % 10);
    return s;
}
bool solve(int n) {
    int slow = n, fast = nxt(n);
    while (fast != 1 && slow != fast) {
        slow = nxt(slow);
        fast = nxt(nxt(fast));
    }
    return fast == 1;
}
