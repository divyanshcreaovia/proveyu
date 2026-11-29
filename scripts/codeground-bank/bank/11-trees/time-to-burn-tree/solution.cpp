int answer;

int height(TreeNode* n) {                      // edges on the longest downward path, -1 for null
    if (!n) return -1;
    return 1 + max(height(n->left), height(n->right));
}

// returns the distance from n down to the start node, or -1 if start is not in n's subtree
int walk(TreeNode* n, int start) {
    if (!n) return -1;
    if (n->val == start) { answer = max(answer, height(n)); return 0; }
    int l = walk(n->left, start);
    if (l >= 0) { answer = max(answer, l + 1 + 1 + height(n->right)); return l + 1; }
    int r = walk(n->right, start);
    if (r >= 0) { answer = max(answer, r + 1 + 1 + height(n->left)); return r + 1; }
    return -1;
}

int solve(TreeNode* root, int start) {
    answer = 0;
    walk(root, start);
    return answer;
}
