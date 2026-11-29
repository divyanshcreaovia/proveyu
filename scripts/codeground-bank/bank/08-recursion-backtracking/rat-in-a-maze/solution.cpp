static int N;
static vector<vector<int>> G;
static string path;
static vector<string> found;

static void walk(int r, int c) {
    if (r == N - 1 && c == N - 1) { found.push_back(path); return; }
    G[r][c] = 2;  // on the current path
    const int dr[4] = {-1, 1, 0, 0}, dc[4] = {0, 0, -1, 1};
    const char mv[4] = {'U', 'D', 'L', 'R'};
    for (int k = 0; k < 4; k++) {
        int a = r + dr[k], b = c + dc[k];
        if (a < 0 || b < 0 || a >= N || b >= N || G[a][b] != 1) continue;
        path.push_back(mv[k]);
        walk(a, b);
        path.pop_back();
    }
    G[r][c] = 1;
}

vector<string> solve(vector<vector<int>>& maze) {
    N = maze.size();
    G = maze;
    path.clear();
    found.clear();
    if (G[0][0] == 1 && G[N - 1][N - 1] == 1) walk(0, 0);
    sort(found.begin(), found.end());
    return found;
}
