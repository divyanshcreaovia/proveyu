int remaining, answer;

void inorder(TreeNode* node) {
    if (!node || remaining == 0) return;
    inorder(node->left);
    if (remaining == 0) return;
    if (--remaining == 0) { answer = node->val; return; }
    inorder(node->right);
}

int solve(TreeNode* root, int k) {
    remaining = k;
    answer = 0;
    inorder(root);
    return answer;
}
