vector<vector<int>> solve(int n) {
    // iterative: move i (1-based) moves the disc at the lowest set bit of i, from (i & (i-1)) % 3 to ((i | (i-1)) + 1) % 3
    // pegs 0,1,2 are rods 1,2,3 for odd n and rods 1,3,2 for even n
    vector<vector<int>> moves;
    int peg[3];
    if (n % 2 == 1) { peg[0] = 1; peg[1] = 2; peg[2] = 3; }
    else { peg[0] = 1; peg[1] = 3; peg[2] = 2; }
    for (int i = 1; i < (1 << n); i++) {
        int from = (i & (i - 1)) % 3, to = ((i | (i - 1)) + 1) % 3;
        moves.push_back({peg[from], peg[to]});
    }
    return moves;
}
