int heightOrMinus(TreeNode* n) {
    if (!n) return 0;
    int a = heightOrMinus(n->left);
    if (a < 0) return -1;
    int b = heightOrMinus(n->right);
    if (b < 0 || abs(a - b) > 1) return -1;
    return 1 + max(a, b);
}

bool solve(TreeNode* root) {
    return heightOrMinus(root) >= 0;
}
