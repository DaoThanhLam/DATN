 const avatarInput = document.getElementById('avatarFile');
    const avatarPreview = document.getElementById('avatarPreview');

    const originalAvatarSrc = avatarPreview.src;

    avatarInput.addEventListener('change', function () {
        const file = this.files[0];

        if (!file) return;

        const allowedTypes = ['image/jpeg', 'image/png', 'image/webp'];

        if (!allowedTypes.includes(file.type)) {
            alert('Vui lòng chọn ảnh JPG, PNG hoặc WEBP.');
            this.value = '';
            return;
        }

        if (file.size > 5 * 1024 * 1024) {
            alert('Ảnh đại diện không được vượt quá 5 MB.');
            this.value = '';
            return;
        }

        avatarPreview.src = URL.createObjectURL(file);
    });

    document.querySelector('form').addEventListener('reset', function () {
        setTimeout(function () {
            avatarInput.value = '';
            avatarPreview.src = originalAvatarSrc;
        }, 0);
    });