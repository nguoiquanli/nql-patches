function (vi, dark, mini) {
    'use strict';
    const doc = document;
    if (window.__nqlTuyaPanel) return true;
    if (!doc.documentElement) return false;
    // Never modify external sites opened from a panel.
    if (/^https?:$/.test(location.protocol) && !window.gzlConstant &&
        !/(^|\.)(tuya\.com|tuyaeu\.com|tuyaus\.com|tuyacn\.com|thingclips\.com|tuya\.cn)$/.test(location.hostname)) return;
    const labels = new Map([
        ['device settings', 'Cài đặt thiết bị'], ['general settings', 'Cài đặt chung'],
        ['split quick controls', 'Tách điều khiển nhanh'], ['accessory management', 'Quản lý phụ kiện'],
        ['display remote control', 'Hiển thị điều khiển từ xa'], ['device network', 'Mạng thiết bị'],
        ['device review', 'Đánh giá thiết bị'], ['all on', 'Bật tất cả'], ['all off', 'Tắt tất cả'],
        ['timer', 'Hẹn giờ'], ['setting', 'Cài đặt'], ['settings', 'Cài đặt'],
        ['on', 'Bật'], ['off', 'Tắt'], ['đây là phiên bản mới nhất', 'Đã cập nhật'],
        ['this is the latest version', 'Đã cập nhật'], ['offline notification', 'Thông báo ngoại tuyến'],
        ['device information', 'Thông tin thiết bị'], ['remove device', 'Gỡ bỏ thiết bị'],
        ['share device', 'Chia sẻ thiết bị'], ['check device network', 'Kiểm tra mạng thiết bị']
    ]);
    const firmware = /^(?:kiểm tra (?:bản )?(?:nâng cấp|ngâng cấp|cập nhật) (?:firmware|phần mềm|chương trình cơ sở)|(?:check (?:for )?)?firmware (?:upgrade|update)s?|(?:nâng cấp|cập nhật) firmware)$/;
    const skip = 'input,textarea,select,script,style,video,canvas,svg,img,[contenteditable=true]';
    let enabled = !mini;
    const seen = new WeakSet();
    const pending = new Set();
    let scheduled = false;
    function queue(node) {
        if (!node) return;
        pending.add(node);
        if (!scheduled) {
            scheduled = true;
            Promise.resolve().then(flush);
        }
    }
    const observer = new MutationObserver(changes => {
        for (const change of changes) {
            if (change.type === 'childList') {
                for (const node of change.addedNodes) queue(node);
            } else queue(change.target);
        }
    });
    function watch(root) {
        if (seen.has(root)) return;
        seen.add(root);
        observer.observe(root, {subtree:true, childList:true, characterData:true,
            attributes:true, attributeFilter:['class','style','aria-checked']});
    }
    function pale(value) {
        const c = value.match(/[\d.]+/g);
        return c && c.length >= 3 && (c.length < 4 || +c[3] > .6) && Math.min(...c.slice(0,3)) >= 190;
    }
    function coversPanel(el) {
        return innerWidth > 0 && innerHeight > 0 &&
            el.offsetWidth >= innerWidth * .88 && el.offsetHeight >= innerHeight * .58;
    }
    let settings = false;
    function controls(el) {
        if (!el.style) return false;
        const name = [el.localName, el.id, el.getAttribute('class'), el.getAttribute('role'),
            el.getAttribute('aria-label')].join(' ').toLowerCase();
        const set = (key, value) => {
            if (el.style.getPropertyValue(key) !== value && el.style.getPropertyPriority(key) !== 'important')
                el.style.setProperty(key, value, 'important');
        };
        if (/switch|toggle/.test(name) && !/switch.*(row|cell|item|label|wrapper)/.test(name)) {
            if (/thumb|knob|handle|dot/.test(name)) {
                set('background-color','rgb(225, 225, 228)');
            } else if (el.offsetWidth > 0 && el.offsetWidth < 90) {
                // Outline works on image and custom controls without covering the on-state fill.
                set('box-shadow','inset 0 0 0 1px rgba(255, 255, 255, 0.42)');
                if (el.getAttribute('aria-checked') === 'false' || /[-_]off\b/.test(name))
                    set('background-color','rgb(91, 91, 96)');
                else if (el.style.backgroundColor === 'rgb(91, 91, 96)')
                    el.style.removeProperty('background-color');
            }
            else return false;
            return true;
        }
        if (/(?:^|[-_ ])(?:back|arrow|chevron|navback|return)(?:[-_ ]|$)/.test(name)
                && el.offsetWidth <= 60 && el.offsetHeight <= 60) {
            set('color','rgb(255, 255, 255)');
            if (/^(img|svg|image)$/.test(el.localName) || !el.children.length)
                set('filter','brightness(0) invert(1)');
            return true;
        }
        return false;
    }
    function tint(el) {
        const css = getComputedStyle(el);
        const bg = css.backgroundColor, ink = css.color, image = css.backgroundImage;
        const gradient = image.match(/rgba?\([^)]+\)/g);
        if (image.includes('url(') && coversPanel(el)) {
            // Keep labels, icons and the smaller switch illustrations outside the dimming layer.
            if (el.style.backgroundBlendMode !== 'multiply')
                el.style.setProperty('background-blend-mode','multiply','important');
            if (el.style.backgroundColor !== 'rgb(30, 36, 45)')
                el.style.setProperty('background-color','#1e242d','important');
        } else if (gradient && !image.includes('url(') && gradient.every(stop =>
                pale(stop) || /^rgba\([^)]*,\s*0(?:\.0+)?\)$/.test(stop))) {
            el.style.setProperty('background-image',settings ? 'linear-gradient(#000,#000)' :
                'linear-gradient(#162334,#000000)','important');
        }
        if (!image.includes('url(') && el === doc.documentElement && bg === 'rgba(0, 0, 0, 0)')
            el.style.setProperty('background-color', '#000000', 'important');
        if (!image.includes('url(') && pale(bg)) el.style.setProperty('background-color',
            bg.startsWith('rgb(255, 255, 255') && el !== doc.body && el !== doc.documentElement && !coversPanel(el) ? '#1b1b1b' : '#000000', 'important');
        const c = ink.match(/[\d.]+/g);
        if (settings && el.childElementCount === 0 &&
                /^(device settings|general settings|cài đặt thiết bị|cài đặt chung)$/i.test(el.textContent.trim())) {
            if (el.style.color !== 'rgb(158, 158, 162)')
                el.style.setProperty('color','rgb(158, 158, 162)','important');
            return;
        }
        if (image.includes('url(') && !coversPanel(el)) return;
        if (c && (c.length === 3 || +c[3] > .45) && Math.max(...c.slice(0,3)) < 160 &&
            Math.max(...c.slice(0,3)) - Math.min(...c.slice(0,3)) < 48)
            el.style.setProperty('color', +c[0] > 95 ? '#bec0c6' : '#f1f2f4', 'important');
        // Keep light labels legible over canvases and third-party artwork.
        if (mini && !settings && css.textShadow === 'none' && Array.from(el.childNodes).some(
                n => n.nodeType === 3 && n.data.trim()) && pale(css.color))
            el.style.setProperty('text-shadow','0 1px 3px #000, 0 0 2px #000','important');
    }
    function visit(el) {
        if (el.nodeType === 3) {
            if (!vi || el.length > 96 || !el.parentElement || el.parentElement.closest(skip)) return;
            const key = el.data.normalize('NFC').replace(/[\u200b-\u200f\ufeff]/g,'')
                .trim().replace(/\s+/g,' ').toLowerCase();
            const label = firmware.test(key) ? 'Cập nhật phần mềm' : labels.get(key);
            if (label && label !== el.data) {
                el.data = label;
                if (label === 'Cập nhật phần mềm') el.parentElement.style.setProperty('white-space','normal','important');
            }
            return;
        }
        if (el.nodeType === 1) {
            const control = settings && controls(el);
            if (control && /^(svg|img|image)$/.test(el.localName)) return;
            if (dark && el.tagName === 'IMG' && coversPanel(el) &&
                /^(absolute|fixed)$/.test(getComputedStyle(el).position) &&
                el.style.filter !== 'brightness(0.16)')
                el.style.setProperty('filter','brightness(0.16)','important');
            if (el.matches(skip) || el.isContentEditable) return;
            if (dark && !control) tint(el);
            if (el.shadowRoot) { watch(el.shadowRoot); visit(el.shadowRoot); }
        }
        for (const child of el.childNodes) visit(child);
    }
    function flush() {
        scheduled = false;
        if (!doc.body) return;
        if (!enabled) {
            const text = doc.body.textContent;
            enabled = /device settings|general settings|split quick controls|device network|firmware|gỡ bỏ thiết bị|cài đặt thiết bị|all on.*all off|alarm clock|đồng hồ báo thức|bật tất cả.*tắt tất cả/is.test(text)
                || /deviceId|devId|groupId/.test(Object.keys((window.gzlConstant || {}).initialProperties || {}).join(' '));
            if (enabled) pending.add(doc.documentElement);
        }
        if (enabled && dark) {
            const next = /device settings|general settings|cài đặt thiết bị|cài đặt chung|gỡ bỏ thiết bị|remove device/i.test(doc.body.textContent);
            if (next !== settings) {
                settings = next;
                pending.add(doc.documentElement);
            }
        }
        const batch = [...pending];
        pending.clear();
        if (!enabled) return;
        for (const node of batch) if (node.isConnected) visit(node);
    }
    window.__nqlTuyaPanel = true;
    watch(doc.documentElement);
    if (!doc.body) doc.addEventListener("DOMContentLoaded", () => queue(doc.documentElement), {once:true});
    pending.add(doc.documentElement);
    flush();
    // Images and style sheets can finish loading after the first DOM mutation.
    doc.addEventListener('load', event => {
        if (event.target.tagName === 'IMG') queue(event.target);
        if (event.target.tagName === 'LINK') queue(doc.documentElement);
    }, true);
    window.addEventListener('resize', () => queue(doc.documentElement));
    return true;
}
